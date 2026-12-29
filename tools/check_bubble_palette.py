"""Recolor every original bubble layout on the host and check what the colors turn into."""
from pathlib import Path
import colorsys
import json
import os
import shutil
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
CHOICES = [0xFFFF6FAE, 0xFF7B4DFF, 0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFD53D, 0xFFFFFFFF, 0xFF000000, 0xFF202028]
HARNESS = '''package org.aliveclean;
import java.util.*;
final class BubbleMotion {static final int STRIDE=36;}
public class PaletteHarness {
    public static void main(String[] args){
        Scanner in=new Scanner(System.in).useLocale(Locale.ROOT);StringBuilder out=new StringBuilder();
        while(in.hasNext()){
            int bubble=(int)in.nextLong(),background=(int)in.nextLong();float[][] states=new float[3][160];
            for(float[] state:states)for(int i=0;i<160;i++)state[i]=in.nextFloat();
            for(float[] state:BubblePalette.recolor(states,bubble,background)){for(float v:state)out.append(v).append(' ');}
            out.append((char)10);
        }
        System.out.print(out);
    }
}'''


def recolor(jobs):
    """jobs: (three states of 160 values, bubble color, background color)."""
    home = Path(os.environ.get('JAVA_HOME', '')) / 'bin'
    javac, java = (str(home / n) if os.environ.get('JAVA_HOME') and shutil.which(str(home / n)) else shutil.which(n) for n in ('javac', 'java'))
    with tempfile.TemporaryDirectory(prefix='openalive-palette-') as temporary:
        out = Path(temporary)
        (out / 'PaletteHarness.java').write_text(HARNESS, encoding='utf8')
        subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(out), str(out / 'PaletteHarness.java'),
                        str(ROOT / 'app/java/org/aliveclean/BubblePalette.java')], check=True)
        text = '\n'.join(' '.join([str(b), str(f), *(repr(v) for s in states for v in s)]) for states, b, f in jobs)
        lines = subprocess.run([java, '-cp', str(out), 'org.aliveclean.PaletteHarness'], input=text, text=True,
                               stdout=subprocess.PIPE, check=True).stdout.splitlines()
    rows = [[float(v) for v in line.split()] for line in lines]
    return [[row[i * 160:i * 160 + 160] for i in range(3)] for row in rows]


def layout(variant):
    scenes = json.loads((ROOT / f'app/assets/bubble/v{variant}.json').read_text(encoding='utf8'))
    return [[v for sphere in s['spheres'] for v in sphere] + s['background'] for s in scenes]


def main():
    color_slots = {b * 36 + at + c for b in range(3) for at in (5, 9, 18, 27) for c in range(3)} | {108 + i * 4 + c for i in range(13) for c in range(3)}
    jobs = [(layout(v), b, f) for v in range(201, 206) for b in CHOICES for f in CHOICES]
    results = recolor(jobs)
    assert len(results) == len(jobs)
    for (states, bubble, floor), result in zip(jobs, results):
        for scene in range(3):
            for i in range(160):
                value = result[scene][i]
                if i not in color_slots:
                    assert abs(value - states[scene][i]) < 1e-3, f'layout or opacity changed at {i}'
                else:
                    assert 0 <= value <= 1, f'color out of range at {i}: {value}'
        assert all(max(result[0][108 + i * 4:111 + i * 4]) < .002 for i in range(13)), 'the AOD background must stay black'
        for color, slots in ((floor, [108 + i * 4 for i in range(12)]), (bubble, [b * 36 + 9 + l * 9 for b in range(3) for l in range(3)])):
            want = colorsys.rgb_to_hls(*((color >> s & 255) / 255 for s in (16, 8, 0)))
            for scene in (1, 2):
                for at in slots:
                    hue, light, strength = colorsys.rgb_to_hls(*result[scene][at:at + 3])
                    if want[2] < .01:
                        assert strength < .02 or not .02 < light < .98, 'a grey choice must stay grey'
                    elif strength > .05 and .05 < light < .95:
                        turn = abs((hue - want[0] + .5) % 1 - .5) * 360
                        assert turn <= 33, f'hue is {turn:.0f} degrees away from the chosen color'
    catalog = {e['id']: e for e in json.loads((ROOT / 'app/assets/cosmic/catalog.json').read_text(encoding='utf8'))}
    assert (ROOT / 'app/assets/cosmic' / catalog[206]['thumbnail']).is_file(), 'missing Custom Bubbles thumbnail'
    print('BUBBLE_PALETTE_OK', len(jobs))


if __name__ == '__main__':
    sys.exit(main())
