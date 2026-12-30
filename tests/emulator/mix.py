"""Photo effects over a Vivo wallpaper and the home screen position, on a running emulator with root and the app installed.

Usage: mix.py OUTPUT_DIR [PACKAGE]. Fails if the renderer reports an error or a picture stays the same where it has to change.
Prints one small overview picture as base64 (between SHEET lines), so the result can be judged from the job log alone.
"""
import base64,io,pathlib,re,subprocess,sys,time
import xml.etree.ElementTree as ET
from PIL import Image,ImageChops,ImageDraw,ImageStat

OUT=pathlib.Path(sys.argv[1]);OUT.mkdir(parents=True,exist_ok=True)
PACKAGE=sys.argv[2] if len(sys.argv)>2 else 'org.openalives'
shots,problems=[],[]
def adb(*args,binary=False):
    r=subprocess.run(['adb',*args],capture_output=True,timeout=200);return r.stdout if binary else r.stdout.decode('utf-8','replace')
def shell(command):return adb('shell',command)
def shot(name,wait=2):
    time.sleep(wait);image=Image.open(io.BytesIO(adb('exec-out','screencap','-p',binary=True))).convert('RGB')
    image.save(OUT/f'{len(shots)+1:02}-{name}.png');shots.append((name,image));print('shot',name,flush=True);return image
def nodes():
    for _ in range(4):
        shell('uiautomator dump /sdcard/ui.xml');text=adb('exec-out','cat','/sdcard/ui.xml')
        try:return list(ET.fromstring(text[text.index('<?xml'):]).iter('node'))
        except (ValueError,ET.ParseError):time.sleep(2)
    return []
def box(n):return tuple(map(int,re.findall(r'\d+',n.get('bounds'))))
def find(pattern,which=0):
    hits=[n for n in nodes() if re.fullmatch(pattern,n.get('text') or n.get('content-desc') or '',re.I)]
    return box(hits[which]) if len(hits)>which else None
def tap(pattern,which=0,wait=2):
    for _ in range(4):
        b=find(pattern,which)
        if b:shell(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}');time.sleep(wait);print('tap',pattern,which,flush=True);return True
        time.sleep(2)
    problems.append('not found: '+pattern);print('labels',[n.get('text') for n in nodes() if n.get('text')],flush=True);return False
def slide(name,share):
    b=find(name,-1)
    if not b:problems.append('no slider '+name);return
    y=(b[1]+b[3])//2;shell(f'input swipe {b[0]+60} {y} {int(b[0]+60+(b[2]-b[0]-120)*share)} {y} 400');time.sleep(1)
def differ(a,b,area,least,what):
    value=sum(ImageStat.Stat(ImageChops.difference(a.crop(area),b.crop(area))).mean)/3;print(f'DIFF {what}: {value:.1f}',flush=True)
    if value<least:problems.append(f'no visible change: {what}')
def start(activity,extra='',wait=12):shell(f'am start -W -n {PACKAGE}/org.aliveclean.{activity} {extra}');time.sleep(wait)

print(adb('root'));time.sleep(4);adb('wait-for-device');shell('input keyevent WAKEUP; wm dismiss-keyguard; logcat -c')
for family,name in ((1,'liquid'),(2,'lenticular'),(3,'flash')):
    shell(f'am force-stop {PACKAGE}');start('VivoEditorActivity',f'--ei family {family}',20 if family==1 else 10)
    w,h=(plain:=shot(name)).size;middle=(w//4,h//4,w*3//4,h//2)
    if len(set(plain.crop(middle).resize((16,16)).getdata()))<8:problems.append(name+' shows no picture')
    if not tap('AOD & home effects'):continue
    tap('Galaxy' if family==1 else 'Mountain' if family==2 else 'Set Sail',wait=6);galaxy=shot(name+'-aod')
    differ(plain,galaxy,middle,4,name+' AOD effect')
    tap('Reeded',1,6);differ(plain,shot(name+'-home-reeded'),middle,.5,name+' home effect')
    if family!=1:continue
    shell('input keyevent BACK');time.sleep(2)
    tap('AOD',wait=3);shot('back-to-aod');tap('Lock',wait=0);shot('aod-to-lock',0);shot('lock',3)
    tap('Home position',wait=5);before=shot('position')
    slide('Zoom',.6);b=find('Wallpaper preview.*');x,y=(b[0]+b[2])//2,(b[1]+b[3])//2;differ(before,shot('zoomed'),b,2,'zoom')
    shell(f'input swipe {x} {y} {x+(b[2]-b[0])//3} {y+(b[3]-b[1])//4} 500');placed=shot('dragged')
    slide('Speed',.05);slide('Bounce',.5);time.sleep(4)
    tap('Lock',wait=4);lock=shot('position-lock');differ(before,lock,b,0,'lock stays (info)');differ(placed,lock,b,2,'home and lock position')
    tap('Done',wait=4);tap('Home',wait=4);shot('editor-home')
    tap('Apply');tap('Set wallpaper',wait=3);tap('Home and lock screens?|Home screen and lock screen|Home & lock screens?',wait=12)
    shell('input keyevent HOME');applied=shot('phone-home',6)
    shell('input keyevent SLEEP');time.sleep(5);shell('input keyevent WAKEUP');locked=shot('phone-lock',4)
    shell('wm dismiss-keyguard');shot('phone-unlocking',0);shot('phone-home-again',5);differ(applied,locked,(w//4,h//3,w*3//4,h*3//5),2,'phone lock and home')
# The same position for a photo and a live wallpaper with its own mesh and multisampling.
start('MainActivity','--ez photo_editor true --ei scene 2',12);shot('photo-home');tap('Position',wait=5);shot('photo-position')
slide('Zoom',.5);shot('photo-zoomed');tap('Done',wait=3)
start('MainActivity','--ei cosmic_variant 4 --ei scene 2',12);live=shot('live');shell(f'am start -n {PACKAGE}/org.aliveclean.HomePositionActivity');time.sleep(5)
still=shot('live-position');slide('Zoom',.9);b=find('Wallpaper preview.*');differ(still,shot('live-zoomed'),b,2,'live wallpaper zoom')

log=adb('logcat','-d');(OUT/'logcat.txt').write_text(log)
bad=[l[:500] for l in log.splitlines() if re.search(r' [EF] AliveClean|E AndroidRuntime|FATAL',l)]
print('=== errors');print('\n'.join(bad[:80]))
if bad:problems.append(f'{len(bad)} error lines')
cells=[]
for name,image in shots:
    image=image.resize((216,216*image.height//image.width));ImageDraw.Draw(image).text((4,4),name,fill=(255,255,0),stroke_width=2,stroke_fill=(0,0,0));cells.append(image)
high=max(c.height for c in cells);sheet=Image.new('RGB',(216*8,high*((len(cells)+7)//8)))
for i,c in enumerate(cells):sheet.paste(c,(216*(i%8),high*(i//8)))
sheet.save(OUT/'sheet.jpg',quality=60);data=base64.b64encode((OUT/'sheet.jpg').read_bytes()).decode()
print('SHEET BEGIN');print('\n'.join(data[i:i+2000] for i in range(0,len(data),2000)));print('SHEET END')
print('MIX_OK' if not problems else 'MIX_FAILED '+'; '.join(problems));sys.exit(bool(problems))
