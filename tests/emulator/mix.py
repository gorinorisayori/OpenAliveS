"""Photo effects over a Vivo wallpaper and the home screen position, on a running emulator with root and the app installed.

Usage: mix.py OUTPUT_DIR [PACKAGE] [vivo|liquid|screens|photos|live]. Fails if the renderer reports an error or a picture stays the same where it has to change.
Prints one small overview picture as base64 (between SHEET lines), so the result can be judged from the job log alone.
"""
import base64,io,pathlib,re,subprocess,sys,time
import xml.etree.ElementTree as ET
from PIL import Image,ImageChops,ImageDraw,ImageStat

OUT=pathlib.Path(sys.argv[1]);OUT.mkdir(parents=True,exist_ok=True)
PACKAGE=sys.argv[2] if len(sys.argv)>2 else 'org.openalives'
PARTS=sys.argv[3:] or ['vivo','liquid','screens','photos','live']
shots,problems,stalls=[],[],[]
def adb(*args,binary=False):
    r=subprocess.run(['adb',*args],capture_output=True,timeout=200);return r.stdout if binary else r.stdout.decode('utf-8','replace')
def shell(command):return adb('shell',command)
def shot(name,wait=2):
    time.sleep(wait);image=Image.open(io.BytesIO(adb('exec-out','screencap','-p',binary=True))).convert('RGB')
    image.save(OUT/f'{len(shots)+1:02}-{name}.png');shots.append((name,image));print('shot',name,flush=True);return image
logs=[]
def lacking(text):
    # The liquid compiles its ES 3.2 shader once it starts to move. Without ES 3.2 that ends the renderer, here only.
    return not modern and re.search(r"Vivo frame failed\s*\n[^\n]*'320' : version number not supported",text) is not None
def expected():logs.append(adb('logcat','-d')) # Errors after this are known: shaders the emulator lacks.
def renderer(name):
    # What the app itself reported so far, for a picture that is wrong without an error.
    print('app log',name);print('\n'.join(l[:300] for l in adb('logcat','-d').splitlines() if re.search(r'AliveClean|E AndroidRuntime|FATAL|GL_INVALID|GLConsumer',l))[-6000:],flush=True)
def nodes():
    for _ in range(4):
        shell('uiautomator dump /sdcard/ui.xml');text=adb('exec-out','cat','/sdcard/ui.xml')
        try:found=list(ET.fromstring(text[text.index('<?xml'):]).iter('node'))
        except (ValueError,ET.ParseError):time.sleep(2);continue
        stuck=[n.get('text') for n in found if "isn't responding" in (n.get('text') or '')];wait=[n for n in found if n.get('text')=='Wait']
        if not stuck or not wait:return found
        # The emulator draws everything in software and can fall behind. Shown in the log, because a real hang looks the same.
        print('SLOW',stuck,flush=True);b=box(wait[0])
        if len(stalls)<3:print(shell("f=$(ls -t /data/anr/* | head -1); echo $f; head -c 1200 $f; grep -A25 '^\"main\"' $f | head -40"),flush=True)
        stalls.append(stuck[0]);shell(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}');time.sleep(8)
    return []
def box(n):return tuple(map(int,re.findall(r'\d+',n.get('bounds'))))
def find(pattern,which=0):
    hits=[n for n in nodes() if re.fullmatch(pattern,n.get('text') or n.get('content-desc') or '',re.I)]
    return box(hits[which]) if hits and len(hits)>which else None
def tap(pattern,which=0,wait=2):
    for _ in range(4):
        b=find(pattern,which)
        if b:shell(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}');time.sleep(wait);print('tap',pattern,which,flush=True);return True
        time.sleep(2)
    problems.append('not found: '+pattern);print('labels',[n.get('text') for n in nodes() if n.get('text')],flush=True);return False
def reveal(label,down,w,h):
    # Scrolls the open panel until the label shows, and reports which swipe it took.
    for attempt,(x,near,far,wait) in enumerate(((50,74,92,400),(50,74,92,1000),(33,70,94,700),(67,70,94,1500))):
        if find(label):print('reveal',label,'after',attempt,'swipes',flush=True);return
        a,b=(far,near) if down else (near,far)
        shell(f'input swipe {w*x//100} {h*a//100} {w*x//100} {h*b//100} {wait}');time.sleep(2);shot('scroll-'+label.replace(' ','').lower()+str(attempt+1),0)
    if not find(label):print('reveal',label,'never',flush=True)
def slide(name,share):
    b=find(name,-1)
    if not b:problems.append('no slider '+name);return
    y=(b[1]+b[3])//2;shell(f'input swipe {b[0]+60} {y} {int(b[0]+60+(b[2]-b[0]-120)*share)} {y} 400');time.sleep(1)
def shading():
    # How much the colors inside the Set Sail glass ball vary.
    image=shots[-1][1];w,h=image.size;ball=image.crop((w*45//100,h*22//100,w*55//100,h*29//100)).resize((8,8))
    stat=ImageStat.Stat(ball);print('DIFF glass ball',shots[-1][0],'mean',[round(v) for v in stat.mean[:3]],'spread',[round(v,1) for v in stat.stddev[:3]],'grid',[p[:3] for p in ball.resize((3,3)).getdata()])
    flat=max(stat.stddev[:3])<4;harsh=sum(max(p[:3])>253 and min(p[:3])<2 for p in ball.getdata())>32
    if flat or harsh:problems.append(f'{shots[-1][0]}: the glass ball has '+('one flat color' if flat else 'only extreme colors'))
def moves(name,area,least,wait=1.2):
    # Whether the picture changes by itself or after a swipe: once untouched, once after swiping, once after tilting.
    x,y=(area[0]+area[2])//2,(area[1]+area[3])//2;reach=(area[2]-area[0])//2
    first=shot(name,3);still=shot(name+'-still',wait);differ(first,still,area,0,name+' untouched (info)')
    for _ in range(2):shell(f'input swipe {x+reach} {y} {x-reach} {y} 250')
    differ(still,touched:=shot(name+'-touched',0),area,0,name+' after touch (info)')
    print('emulator sensor',adb('emu','sensor','set','acceleration','6:7:3').strip());time.sleep(.3);adb('emu','sensor','set','acceleration','-6:7:3');time.sleep(.3)
    differ(touched,shot(name+'-tilted',0),area,least,name+' after tilt');adb('emu','sensor','set','acceleration','0:9.8:0')
    print('touch windows',name,[l.strip()[:300] for l in shell('dumpsys input').splitlines() if 'WALLPAPER' in l][:6]);print(shell(f'pm list packages -U {PACKAGE}; dumpsys sensorservice | sed -n "/active connections/,/Previous Reg/p" | head -50'))
def differ(a,b,area,least,what):
    value=sum(ImageStat.Stat(ImageChops.difference(a.crop(area),b.crop(area))).mean)/3;print(f'DIFF {what}: {value:.1f}',flush=True)
    if value<least:problems.append(f'no visible change: {what}')
def opened():
    # Nothing after this means anything if the app is not on the screen.
    front=shell('dumpsys activity activities | grep -m1 -i topResumedActivity')
    if PACKAGE+'/' not in front:raise RuntimeError('the app is not in front: '+front.strip()+' '+shell(f'pm path {PACKAGE}; logcat -d -b events | grep -E "am_(crash|anr|proc_died)" | tail -5'))
# In a cleared task: an editor that is already open would only come back to the front and ignore the extras.
def start(activity,extra='',wait=12):shell(f'am start -W -f 0x10008000 -n {PACKAGE}/org.aliveclean.{activity} {extra}');time.sleep(wait);opened()

def unlock():
    shell('wm dismiss-keyguard');time.sleep(2)
    for d in '1234':tap(d,wait=.2)
    tap('Enter|OK',wait=0)
def showing():return 'isKeyguardShowing=true' in shell('dumpsys window')
def pin(home,moving=True):
    # A lock screen with a real PIN: the liquid has to move there, and the home scene has to follow the unlock.
    w,h=home.size;area=(w//5,h*2//5,w*4//5,h*3//5);lower=(w//4,h//3,w*3//4,h*3//5);print(shell('locksettings set-pin 1234'))
    if moving:moves('moving-home',area,0)
    for attempt in range(2):
        shell('input keyevent SLEEP');time.sleep(9);shell('input keyevent WAKEUP');time.sleep(2);print('keyguard',showing())
        if not showing():problems.append('no lock screen with a PIN')
        if moving and attempt==0:moves('moving-pin-lock',area,.3 if modern else 0)
        locked=shot('pin-lock');differ(home,locked,lower,2,'lock scene behind the PIN lock')
        unlock();shot('pin-unlocking',0);back=shot('pin-home',4);differ(locked,back,lower,2,'home scene after the PIN')
        close=sum(ImageStat.Stat(ImageChops.difference(home.crop(lower),back.crop(lower))).mean)/3;print('DIFF home again',round(close,1))
        if showing():problems.append('the PIN did not unlock')
        elif close>4:problems.append('not the home scene after the PIN')
    print(shell('locksettings clear --old 1234'));shell('input keyevent HOME')
def alike(a,b,area,what,most=4):
    value=sum(ImageStat.Stat(ImageChops.difference(a.crop(area),b.crop(area))).mean)/3;print(f'SAME {what}: {value:.1f}',flush=True)
    if value>most:problems.append(f'changed: {what}')
def pick(number):tap('Meizu static wallpapers',wait=5);tap(f'Meizu wallpaper {number}( . dark)?',wait=8)
def stages():
    # AOD, lock screen and home screen, each with a photo of its own; first in the editor, then applied.
    start('MainActivity','--ez photo_editor true --ei scene 1',12);w,h=(lock:=shot('own-lock-before')).size;middle=(w//4,h//3,w*3//4,h*3//5);top=(w//4,h//10,w*3//4,h*3//10)
    tap('AOD',wait=5);tap('Style');tap('Light Start',wait=8);shared=shot('own-aod-shared');tap('AOD photo',wait=3);pick(3);aod=shot('own-aod',5);shell('input keyevent BACK') if find('Same as lock') else None;tap('Style',wait=4);own=shot('own-aod-choices');differ(shared,own,top,.6,'AOD photo of its own');shell('input keyevent BACK');time.sleep(2)
    tap('Lock screen|Lock',wait=0);shot('own-waking',0);alike(lock,shot('own-lock',4),middle,'lock photo after choosing an AOD photo')
    tap('Launcher',wait=5);tap('Home photo',wait=3);pick(9);home=shot('own-home',3);differ(lock,home,middle,3,'home photo of its own')
    tap('Lock screen|Lock',wait=5);alike(lock,shot('own-lock-again'),middle,'lock photo after choosing a home photo')
    tap('AOD',wait=6);alike(aod,shot('own-aod-again'),top,'AOD photo after choosing a home photo',.4)
    tap('Launcher',wait=5);tap('Apply( to)?');tap('Set wallpaper',wait=3);tap('Home and lock screens?|Home screen and lock screen|Home & lock screens?',wait=12)
    # Without a PIN the emulator has no lock screen and wakes up on the home screen.
    shell('input keyevent HOME');pin(shot('own-phone-home',5),False)
    # Leave Light has a framed photo; lock and home keep theirs. Then AOD goes back to the lock screen photo.
    start('MainActivity','--ez photo_editor true --ei scene 0',12);tap('Style');tap('Leave Light',wait=7);shot('own-leave-light');shell('input keyevent BACK');time.sleep(1)
    tap('Lock screen|Lock',wait=6);alike(lock,shot('own-leave-light-lock'),middle,'lock photo with Leave Light')
    tap('Launcher',wait=0);shot('own-leave-light-fading',0);alike(home,shot('own-leave-light-home',4),middle,'home photo with Leave Light')
    tap('AOD',wait=5);tap('Style');tap('Set Sail',wait=6);tap('Light Start',wait=8);alike(own,shot('own-aod-kept'),top,'AOD photo after Leave Light',.4);tap('Same as lock',wait=8);differ(own,shot('own-aod-same'),top,.6,'AOD back to the lock photo');shell('input keyevent BACK')
def run():
    global modern
    print(adb('root'));time.sleep(4);adb('wait-for-device');shell('input keyevent WAKEUP; wm dismiss-keyguard; logcat -c')
    # The flash card and most live wallpapers have ES 3.2 shaders, which the software renderer of the emulator lacks.
    modern='OpenGL ES 3.2' in shell('dumpsys SurfaceFlinger | grep GLES');print('ES 3.2:',modern)
    for part in PARTS:{'vivo':vivo,'liquid':liquid,'screens':screens,'photos':photos,'live':live}[part]()
def liquid():
    # A photo of its own for AOD and home screen under the liquid effect; first in the editor, then applied.
    for attempt in range(4):
        shell(f'am force-stop {PACKAGE}');expected();shell('logcat -c');start('VivoEditorActivity','--ei family 1',20)
        w,h=(lock:=shot('liquid')).size;middle=(w//4,h//4,w*3//4,h//2)
        if len(set(lock.crop(middle).resize((16,16)).getdata()))>=8:break
        renderer('liquid')
        if not lacking(adb('logcat','-d')):problems.append('liquid shows no picture');break
        print('moved without ES 3.2, starting again');shell('logcat -c')
    else:problems.append('liquid never showed a picture')
    tap('AOD',wait=4);shared=shot('liquid-aod-shared');tap('AOD photo',wait=3);pick(3);aod=shot('liquid-aod',3);differ(shared,aod,middle,3,'liquid AOD photo of its own')
    tap('Lock screen',wait=0);shot('liquid-waking',0);alike(lock,shot('liquid-lock',4),middle,'liquid lock photo after choosing an AOD photo',6)
    tap('Launcher',wait=4);tap('Home photo',wait=3);pick(9);home=shot('liquid-home',3);differ(lock,home,middle,3,'liquid home photo of its own')
    tap('Lock screen',wait=0);shot('liquid-fading',0);alike(lock,shot('liquid-lock-again',4),middle,'liquid lock photo after choosing a home photo',6)
    tap('AOD',wait=5);alike(aod,shot('liquid-aod-again'),middle,'liquid AOD photo after choosing a home photo',6)
    tap('Launcher',wait=5);tap('Apply( to)?');tap('Set wallpaper',wait=3);tap('Home and lock screens?|Home screen and lock screen|Home & lock screens?',wait=12)
    shell('input keyevent HOME');pin(shot('liquid-phone-home',6),False)
    if problems:renderer('liquid with its own photos')
    if lacking(adb('logcat','-d')):print('moved without ES 3.2');shell('logcat -c')
def screens():
    # Every tab of every editor on a screen like the Galaxy A36's, with larger text: all buttons there, whole, and in reach.
    shell('wm size 1080x2340; wm density 450; settings put system font_scale 1.15');time.sleep(6)
    def tab(editor,name,wanted):
        tap({'aod':'AOD','lock':'Lock screen|Lock','home':'Launcher'}[name],wait=4);shot(editor+'-'+name);seen=nodes()
        for label in wanted:
            hits=[box(n) for n in seen if re.fullmatch(label,n.get('text') or '',re.I)];b=hits[-1] if hits else None
            whole=b and b[0]>=0 and b[2]<=1080 and b[3]<=2340 and b[2]-b[0]>40 and b[3]-b[1]>20
            print('BUTTON',editor,name,label,b);whole or problems.append(f'{editor} {name}: no whole button {label}')
    try:
        for editor,command in (('photo','--ez photo_editor true --ei scene 1'),('live','--ei cosmic_variant 501 --ei scene 1')):
            start('MainActivity',command,12)
            tab(editor,'aod',['AOD photo','Style','Position']);tab(editor,'lock',['Wallpaper|.*photo','Texture','Position']);tab(editor,'home',['Home photo','Special effect','Position'])
        start('VivoEditorActivity','--ei family 2',12)
        tab('lenticular','aod',['AOD photo','AOD animation','Position']);tab('lenticular','lock',['Texture','Position']);tab('lenticular','home',['Home photo','Special effect','Position'])
        start('VivoEditorActivity','--ei family 1',20)
        tab('liquid','home',['Home photo','Special effect','Position']);tab('liquid','lock',['Wallpaper','Texture','Position']);tab('liquid','aod',['AOD photo','AOD animation','Position'])
        tap('Position',wait=5);shot('position-from-aod');tap('Done',wait=4)
        # From the home page back to the applied liquid wallpaper, not to the photo editor.
        tap('Apply( to)?');tap('Set wallpaper',wait=3);tap('Home and lock screens?|Home screen and lock screen|Home & lock screens?',wait=12)
        start('HomeActivity','',10);shot('home-page');tap('AOD preview|AOD',wait=20);shot('home-page-aod')
        if not find('AOD animation'):problems.append('the AOD card does not open the applied liquid wallpaper')
    finally:shell('wm size reset; wm density reset; settings put system font_scale 1.0')
    if lacking(adb('logcat','-d')):print('moved without ES 3.2');shell('logcat -c')
def vivo():
    for family,name in ((1,'liquid'),(2,'lenticular'),(3,'flash'))[:3 if modern else 2]:
        for attempt in range(4):
            shell(f'am force-stop {PACKAGE}');expected();shell('logcat -c');start('VivoEditorActivity',f'--ei family {family}',20 if family==1 else 10)
            w,h=(plain:=shot(name)).size;middle=(w//4,h//4,w*3//4,h//2)
            if len(set(plain.crop(middle).resize((16,16)).getdata()))>=8:break
            renderer(name)
            if not lacking(adb('logcat','-d')):problems.append(name+' shows no picture');break
            print('moved without ES 3.2, starting again');shell('logcat -c')
        else:problems.append(name+' never showed a picture')
        tap('AOD',wait=3);original=shot(name+'-aod');tap('AOD animation')
        for effect in ('Set Sail','Leave Light','Moon & Star','Galaxy') if family==1 else ('Set Sail','Mountain'):
            tap(effect,wait=7);differ(original,shot(name+'-'+effect.replace(' ','').replace('&','-').lower()),middle,2,name+' '+effect)
            if effect=='Set Sail':shading()
        shell('input keyevent BACK');time.sleep(1);tap('Lock screen',wait=0);shot(name+'-waking',0);differ(plain,shot(name+'-lock',3),middle,0,name+' lock (info)')
        tap('Launcher',wait=3);tap('Special effect');tap('Reeded',wait=7);differ(plain,shot(name+'-launcher'),middle,.5,name+' launcher effect')
        shell('input keyevent BACK');time.sleep(1)
        if family!=1:continue
        tap('Position',wait=5);before=shot('position')
        slide('Zoom',.6);b=find('Wallpaper preview.*');x,y=(b[0]+b[2])//2,(b[1]+b[3])//2;differ(before,shot('zoomed'),b,2,'zoom')
        shell(f'input swipe {x} {y} {x+(b[2]-b[0])//3} {y+(b[3]-b[1])//4} 500');placed=shot('dragged')
        slide('Speed',.05);slide('Bounce',.5);time.sleep(4)
        tap('Lock',wait=4);lock=shot('position-lock');differ(before,lock,b,0,'lock stays (info)');differ(placed,lock,b,2,'home and lock position')
        tap('Done',wait=4);tap('Launcher',wait=4);shot('editor-home')
        tap('Apply( to)?');tap('Set wallpaper',wait=3);tap('Home and lock screens?|Home screen and lock screen|Home & lock screens?',wait=12)
        shell('input keyevent HOME');applied=shot('phone-home',6)
        shell('input keyevent SLEEP');time.sleep(12);shell('input keyevent WAKEUP');locked=shot('phone-lock',4)
        shell('wm dismiss-keyguard');shot('phone-unlocking',0);shot('phone-home-again',5);differ(applied,locked,(w//4,h//3,w*3//4,h*3//5),0,'phone lock and home (info)');pin(applied)
def photos():
    start('MainActivity','--ez photo_editor true --ei scene 1',12);tap('AOD',wait=4);tap('Style');tap('Set Sail',wait=7);shot('photo-set-sail')
    start('MainActivity','--ez photo_editor true --ei scene 2',12);shot('photo-home');tap('Position',wait=5);shot('photo-position')
    slide('Zoom',.5);shot('photo-zoomed');tap('Done',wait=3)
    stages()
def live():
    # The home position of a live wallpaper with its own mesh and multisampling.
    start('MainActivity','--ei cosmic_variant 301 --ei scene 2',10);shot('live-gradient')
    start('MainActivity','--ei cosmic_variant 501 --ei scene 2',12);shot('live');shell(f'am start -n {PACKAGE}/org.aliveclean.HomePositionActivity');time.sleep(5)
    still=shot('live-position');slide('Zoom',.9);b=find('Wallpaper preview.*');zoomed=shot('live-zoomed')
    if len(set(zoomed.crop(b).resize((16,16)).getdata()))<8:problems.append('the zoomed live wallpaper is blank')
    slide('Zoom',.02);tap('Done',wait=3)
    # The three tabs of a live wallpaper, each with its own effect.
    start('MainActivity','--ei cosmic_variant 501 --ei scene 1',12);w,h=(plain:=shot('live-lock')).size;middle=(w//4,h//4,w*3//4,h//2)
    tap('Texture');tap('Reeded|Reeded glass|Frosted|Frosted glass',wait=7);textured=shot('live-lock-texture');differ(plain,textured,middle,.5,'live lock texture');shell('input keyevent BACK');time.sleep(1)
    tap('AOD',wait=5);original=shot('live-aod');tap('Style')
    for effect in ('Set Sail','Leave Light','Moon & Star','Mountain','Meizu original'):
        # The panel scrolls: Mountain is below the first two rows.
        if effect in ('Mountain','Meizu original'):reveal(effect,effect=='Mountain',w,h)
        tap(effect,wait=7);image=shot('live-'+effect.replace(' ','').lower());differ(original,image,middle,0 if effect=='Meizu original' else 1,'live '+effect)
    tap('Set Sail',wait=6);shell('input keyevent BACK');time.sleep(1);tap('Lock screen|Lock',wait=0);shot('live-waking',0);differ(textured,shot('live-lock-again',4),middle,0,'live lock after AOD (info)')
    tap('Launcher',wait=5);launcher=shot('live-home');tap('Special effect');shot('live-home-effects');tap('Reeded',wait=7);differ(launcher,shot('live-home-reeded'),middle,.5,'live launcher effect');shell('input keyevent BACK')
    # The colors belong to the originals as well; their pictures need ES 3.2.
    if not modern:expected()
    for variant,name in ((1,'orb'),(201,'bubbles')):
        start('MainActivity',f'--ei cosmic_variant {variant} --ei scene 2',10);shot(name);tap('Colors',wait=3);shot(name+'-colors')
        if not find('Use my own colors'):problems.append('no colors for '+name)
        shell('input keyevent BACK');time.sleep(1)
    shell('logcat -c') if not modern else None
    differ(still,zoomed,b,2 if len(set(still.crop(b).resize((16,16)).getdata()))>8 else 0,'live wallpaper zoom')
try:run()
except Exception as error:
    import traceback
    traceback.print_exc(file=sys.stdout);problems.append(f'stopped: {error!r}')

log='\n'.join(logs)+'\n'+adb('logcat','-d');(OUT/'logcat.txt').write_text(log)
bad=[l[:500] for l in log.splitlines() if re.search(r' [EF] AliveClean|E AndroidRuntime|FATAL',l)]
# 12301: the preview's surface went away with its page. The next one starts a new renderer.
if any('EGL swap error 12301' in l for l in bad):bad=[l for l in bad if not re.search('frame failed',l,re.I) and '\tat ' not in l and 'swap error 12301' not in l]
print('=== errors');print('\n'.join(bad[:80]))
if bad:problems.append(f'{len(bad)} error lines')
cells=[]
for name,image in shots:
    image=image.resize((216,216*image.height//image.width));ImageDraw.Draw(image).text((4,4),name,fill=(255,255,0),stroke_width=2,stroke_fill=(0,0,0));cells.append(image)
high=max(c.height for c in cells);sheet=Image.new('RGB',(216*8,high*((len(cells)+7)//8)))
for i,c in enumerate(cells):sheet.paste(c,(216*(i%8),high*(i//8)))
sheet.save(OUT/'sheet.jpg',quality=60);data=base64.b64encode((OUT/'sheet.jpg').read_bytes()).decode()
print('SHEET BEGIN');print('\n'.join(data[i:i+2000] for i in range(0,len(data),2000)));print('SHEET END')
print('stalls',stalls);print('MIX_OK' if not problems else 'MIX_FAILED '+'; '.join(problems));sys.exit(bool(problems))
