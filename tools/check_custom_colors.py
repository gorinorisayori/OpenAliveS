"""Recolor the original bubble and orb layouts on the host and check what the colors turn into."""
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
public class ColorHarness {
    static int[] offsets(Scanner in){int[] v=new int[in.nextInt()];for(int i=0;i<v.length;i++)v[i]=in.nextInt();return v;}
    public static void main(String[] args){
        Scanner in=new Scanner(System.in).useLocale(Locale.ROOT);StringBuilder out=new StringBuilder();
        while(in.hasNext()){
            int main=(int)in.nextLong(),floor=(int)in.nextLong(),size=in.nextInt();int[] first=offsets(in),body=offsets(in),second=offsets(in);
            float[][] states=new float[3][size],result=new float[3][];
            for(int s=0;s<3;s++){for(int i=0;i<size;i++)states[s][i]=in.nextFloat();result[s]=states[s].clone();}
            CustomColors.recolor(states,result,first,body,main,second,floor);
            for(float[] state:result)for(float v:state)out.append(v).append(' ');
            out.append((char)10);
        }
        System.out.print(out);
    }
}'''
# Offsets as in BubbleMotion and CosmicMotion.
BUBBLE_COLORS = [b * 36 + at for b in range(3) for at in (5, 9, 18, 27)]
BUBBLES = (BUBBLE_COLORS, BUBBLE_COLORS, [108 + i * 4 for i in range(13)])
ORB = ([10, 14, 18, 22, 26], [10, 18], [30 + i * 4 for i in range(8)])


def recolor(jobs):
    """jobs: (three states, main offsets, reference offsets, main color, background offsets, background color)."""
    home = Path(os.environ.get('JAVA_HOME', '')) / 'bin'
    javac, java = (str(home / n) if os.environ.get('JAVA_HOME') and shutil.which(str(home / n)) else shutil.which(n) for n in ('javac', 'java'))
    with tempfile.TemporaryDirectory(prefix='openalive-colors-') as temporary:
        out = Path(temporary)
        (out / 'ColorHarness.java').write_text(HARNESS, encoding='utf8')
        subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(out), str(out / 'ColorHarness.java'),
                        str(ROOT / 'app/java/org/aliveclean/CustomColors.java')], check=True)
        text = '\n'.join(' '.join(map(str, [main, floor, len(states[0]), len(a), *a, len(r), *r, len(b), *b, *(repr(v) for s in states for v in s)]))
                         for states, a, r, main, b, floor in jobs)
        lines = subprocess.run([java, '-cp', str(out), 'org.aliveclean.ColorHarness'], input=text, text=True,
                               stdout=subprocess.PIPE, check=True).stdout.splitlines()
    rows = [[float(v) for v in line.split()] for line in lines]
    return [[row[i * len(row) // 3:(i + 1) * len(row) // 3] for i in range(3)] for row in rows]


def bubbles(variant):
    scenes = json.loads((ROOT / f'app/assets/bubble/v{variant}.json').read_text(encoding='utf8'))
    return [[v for sphere in s['spheres'] for v in sphere] + s['background'] for s in scenes]


def orb(name):
    """Color values as in CosmicMotion; the other slots hold markers that must survive."""
    config = json.loads((ROOT / f'app/assets/cosmic/v{name}.json').read_text(encoding='utf8'))
    states = []
    for scene in ('aod', 'keyguard', 'unlock'):
        s = config[scene]
        colors = [s[k] for k in ('baseColor', 'stripeColor1', 'stripeColor2', 'stripeColor3', 'highlightColor')]
        for turn in (0, 90, 180, 270):
            colors += [s[f'rotate_{turn}']['startColor'], s[f'rotate_{turn}']['endColor']]
        values = [i / 7 for i in range(10)]
        for c in colors:
            digits = c[1:] if len(c) == 7 else c[3:] + c[1:3]
            values += [int(digits[i:i + 2], 16) / 255 for i in range(0, len(digits), 2)] + ([1.] if len(digits) == 6 else [])
        states.append(values)
    return states


def check_scene(result, offsets, color, label):
    want = colorsys.rgb_to_hls(*((color >> s & 255) / 255 for s in (16, 8, 0)))
    for scene in (1, 2):
        for at in offsets:
            hue, light, strength = colorsys.rgb_to_hls(*result[scene][at:at + 3])
            if not .05 < light < .95:
                continue
            if want[2] < .01:
                assert strength < .02, f'{label}: a grey choice must stay grey'
            elif strength > .05:
                turn = abs((hue - want[0] + .5) % 1 - .5) * 360
                assert turn <= 33, f'{label}: hue is {turn:.0f} degrees away from the chosen color'


def main():
    layouts = [(f'bubbles {v}', bubbles(v), *BUBBLES) for n in range(201, 206) for v in (n, f'{n}_dark')]
    layouts += [(f'orb {n}{dark}', orb(f'{n}{dark}'), *ORB) for n in (1, 3, 4, *range(6, 20)) for dark in ('', '_dark')]
    labels, jobs = [], []
    for label, states, first, body, second in layouts:
        for a in CHOICES:
            for b in CHOICES:
                labels.append(label)
                jobs.append((states, first, body, a, second, b))
    results = recolor(jobs)
    assert len(results) == len(jobs)
    for label, (states, first, body, a, second, b), result in zip(labels, jobs, results):
        slots = {at + c for at in first + second for c in range(3)}
        for scene in range(3):
            for i, value in enumerate(result[scene]):
                if i in slots:
                    assert 0 <= value <= 1, f'{label}: color out of range at {i}: {value}'
                else:
                    assert abs(value - states[scene][i]) < 1e-3, f'{label}: layout or opacity changed at {i}'
        assert all(max(result[0][at:at + 3]) < .002 for at in second), f'{label}: the AOD background must stay black'
        check_scene(result, first, a, label)
        check_scene(result, second, b, label)
    catalog = {e['id']: e for e in json.loads((ROOT / 'app/assets/cosmic/catalog.json').read_text(encoding='utf8'))}
    for variant in (20, 206):
        assert (ROOT / 'app/assets/cosmic' / catalog[variant]['thumbnail']).is_file(), f'missing thumbnail of {variant}'
    print('CUSTOM_COLORS_OK', len(jobs))


if __name__ == '__main__':
    sys.exit(main())
