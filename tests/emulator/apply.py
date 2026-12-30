"""Applies the wallpaper through the system preview on a running emulator and saves what happened.

Usage: apply.py APK OUTPUT_DIR [PACKAGE]. Needs adb. The test app in tests/probe is recognized by its name. The emulator is stock Android, so a pass says nothing
about the preview of a phone vendor; a failure here is a fault of the app.
"""
import pathlib,re,subprocess,sys,time
import xml.etree.ElementTree as ET

APK,OUT=sys.argv[1],pathlib.Path(sys.argv[2]);OUT.mkdir(parents=True,exist_ok=True)
PACKAGE=sys.argv[3] if len(sys.argv)>3 else 'org.openalives';step=0

def adb(*args,check=False,binary=False,timeout=300):
    r=subprocess.run(['adb',*args],capture_output=True,timeout=timeout)
    if check and r.returncode:raise SystemExit(f'adb {args}: {r.stdout!r} {r.stderr!r}')
    return r.stdout if binary else r.stdout.decode('utf-8','replace')
def shell(command):return adb('shell',command)
def nodes():
    for _ in range(4):
        shell('uiautomator dump /sdcard/ui.xml');text=adb('exec-out','cat','/sdcard/ui.xml')
        try:return list(ET.fromstring(text[text.index('<?xml'):]).iter('node'))
        except (ValueError,ET.ParseError):time.sleep(2)
    return []
def look(name):
    global step;step+=1
    (OUT/f'{step:02}-{name}.png').write_bytes(adb('exec-out','screencap','-p',binary=True))
    found=nodes();labels=[n.get('text') or n.get('content-desc') for n in found]
    print(f'--- {step:02} {name}:',[l for l in labels if l],flush=True);return found
def tap(pattern,name,tries=5):
    for _ in range(tries):
        for n in look(name):
            label=n.get('text') or n.get('content-desc') or ''
            if re.fullmatch(pattern,label,re.I) and n.get('enabled')!='false':
                a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')))
                print('tap',label,flush=True);shell(f'input tap {(a+c)//2} {(b+d)//2}');time.sleep(4);return True
        time.sleep(3)
    print('NOT FOUND',pattern,flush=True);return False
def wallpaper(name):
    text=shell('dumpsys wallpaper');(OUT/f'dumpsys-{name}.txt').write_text(text)
    print(f'=== wallpaper {name}');print('\n'.join(l for l in text.splitlines() if re.search(r'omponent|User|which|mWhich|Connection',l))[:3000],flush=True)
    return text

print(shell('getprop ro.build.fingerprint; getprop ro.product.cpu.abilist'))
print(adb('install','-r',APK,check=True,timeout=900))
shell('input keyevent WAKEUP; wm dismiss-keyguard; logcat -c');wallpaper('before')
def preview():
    for _ in range(3):
        if not tap(r'Set wallpaper|Apply|Set','preview',3):return
        if tap(r'(Home and lock screens?|Home screen and lock screen|Home & lock screens?|Set|Apply|Home screen)','destination',2):return
if 'probe' in APK:
    shell('am start -W -n org.aliveprobe/.Main');time.sleep(3);good=0
    for number in '123':
        if tap(number+' .*','probe'):preview();time.sleep(8)
        good+='Probe$'+{'1':'One','2':'Two','3':'Three'}[number] in wallpaper('probe-'+number)
        shell('am start -W -n org.aliveprobe/.Main');time.sleep(3)
    print(next((l for l in (n.get('text') or '' for n in nodes()) if 'now:' in l),'no report'))
    print('PROBE_OK' if good==3 else f'PROBE_FAILED {good}');sys.exit(good!=3)
shell(f'am start -W -n {PACKAGE}/org.aliveclean.MainActivity');time.sleep(12)
tap('Apply( to)?','editor')
time.sleep(5)
preview()
time.sleep(12);look('after')
shell('input keyevent HOME');time.sleep(6);look('home');text=wallpaper('after')
shell('input keyevent SLEEP');time.sleep(6);shell('input keyevent WAKEUP');time.sleep(4);look('lock')
shell('wm dismiss-keyguard');time.sleep(5);look('unlocked');time.sleep(20);last=wallpaper('later')
log=adb('logcat','-d');(OUT/'logcat.txt').write_text(log)
print('=== log');print('\n'.join([l[:400] for l in log.splitlines() if re.search(r'AliveClean|E AndroidRuntime|FATAL|DEBUG   :|allpaper|am_crash|aliveclean|openalives',l) and 'NodeInfoDumper' not in l][-250:]))
ok=PACKAGE+'/' in last;print('APPLY_OK' if ok else 'APPLY_FAILED');sys.exit(0 if ok else 1)
