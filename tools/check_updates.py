"""Check which published release the update check offers, on the host."""
from pathlib import Path
import json
import os
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
JSON = '''package org.json;
import java.util.*;
/** The few calls the update check needs; Android's own classes are stubs outside a device. */
final class Reader {
    final String s;int i;Reader(String s){this.s=s;}
    Object value()throws JSONException{
        while(Character.isWhitespace(s.charAt(i)))i++;
        char c=s.charAt(i);
        if(c=='"')return string();
        if(c=='['){List<Object> l=new ArrayList<>();i++;while(more(']'))l.add(value());return new JSONArray(l);}
        if(c=='{'){Map<String,Object> m=new HashMap<>();i++;while(more('}')){String k=string();while(s.charAt(i++)!=':');m.put(k,value());}return new JSONObject(m);}
        int from=i;while(i<s.length()&&"+-.0123456789aeflnrstu".indexOf(s.charAt(i))>=0)i++;
        String word=s.substring(from,i);if(word.isEmpty())throw new JSONException("at "+i);
        return word.equals("true")?(Object)true:word.equals("false")?(Object)false:word.equals("null")?null:(Object)Long.valueOf(word);
    }
    boolean more(char end){while(Character.isWhitespace(s.charAt(i))||s.charAt(i)==',')i++;if(s.charAt(i)==end){i++;return false;}return true;}
    String string(){StringBuilder b=new StringBuilder();i++;while(s.charAt(i)!='"'){char c=s.charAt(i++);if(c=='\\\\'){c=s.charAt(i++);if(c=='n')c=10;}b.append(c);}i++;return b.toString();}
}
'''
FILES = {
    'org/json/Reader.java': JSON,
    'org/json/JSONException.java': 'package org.json;public class JSONException extends Exception{public JSONException(String m){super(m);}}',
    'org/json/JSONArray.java': '''package org.json;import java.util.*;
public class JSONArray {final List<Object> l;JSONArray(List<Object> l){this.l=l;}
    public JSONArray(String s)throws JSONException{Object v=new Reader(s).value();if(!(v instanceof JSONArray))throw new JSONException("no list");l=((JSONArray)v).l;}
    public int length(){return l.size();}public JSONObject getJSONObject(int i){return (JSONObject)l.get(i);}}''',
    'org/json/JSONObject.java': '''package org.json;import java.util.*;
public class JSONObject {final Map<String,Object> m;JSONObject(Map<String,Object> m){this.m=m;}
    public JSONArray optJSONArray(String k){Object v=m.get(k);return v instanceof JSONArray?(JSONArray)v:null;}
    public String optString(String k){Object v=m.get(k);return v==null?"":v.toString();}
    public boolean optBoolean(String k){return Boolean.TRUE.equals(m.get(k));}
    public long optLong(String k){Object v=m.get(k);return v instanceof Long?(Long)v:0;}}''',
    'org/aliveclean/UpdateTest.java': '''package org.aliveclean;
import java.nio.file.*;import java.util.*;
public class UpdateTest {
    public static void main(String[] args)throws Exception{
        for(String line:Files.readAllLines(Paths.get(args[0]))){
            String[] part=line.split("\\t",2);UpdateRelease r=UpdateRelease.newest(part[1],part[0]);
            System.out.println(r==null?"none":String.join("|",r.version,r.sha256,r.signer,r.url,r.page,""+r.size));
        }
        for(String[] v:new String[][]{{"0.4.44-samsung.10","0.4.44-samsung.9"},{"0.4.45-samsung.1","0.4.44-samsung.9"},{"0.5","0.4.99-samsung.3"},{"0.4.44-samsung.1","0.4.44"},{"1.0","0.4.44-samsung.9"},{"1.0.1","1.0"}})
            if(UpdateRelease.compare(v[0],v[1])<=0||UpdateRelease.compare(v[1],v[0])>=0||UpdateRelease.compare(v[0],v[0])!=0)throw new AssertionError(v[0]+" "+v[1]);
    }
}''',
}
BASE = 'https://github.com/gorinorisayori/OpenAliveS/releases/'
SIGNER = 'ab' * 32


def release(version, tag, body='', **asset):
    name = f'OpenAlive-{version}-arm64-v8a.apk'
    apk = dict(name=name, state='uploaded', digest='sha256:' + '1' * 64, size=643000000, browser_download_url=f'{BASE}download/{tag}/{name}')
    apk.update(asset)
    return dict(tag_name=tag, draft=False, body=body, html_url=f'{BASE}tag/{tag}',
                assets=[dict(name='SHA256SUMS', state='uploaded', digest='sha256:' + '2' * 64, browser_download_url=BASE + 'x'), apk])


def main():
    old, new = release('0.4.44-samsung.2', 'test-2'), release('0.4.44-samsung.10', 'test-10', f'Notes\n\nSigner SHA-256: `{SIGNER}`\n')
    here = '0.4.44-samsung.3'
    cases = [  # installed version, releases, expected version
        (here, [old, new], '0.4.44-samsung.10'), (here, [new, old], '0.4.44-samsung.10'), (here, [old], None),
        ('0.4.44-samsung.10', [old, new], None), ('0.4.44-samsung.9', [old, release('1.0', 'v1.0')], '1.0'), ('1.0', [new, release('1.0', 'v1.0')], None), (here, [], None),
        (here, [dict(new, draft=True)], None), (here, [dict(new, assets=[])], None),
        (here, [release('0.4.45', 'v', state='starter')], None),
        (here, [release('0.4.45', 'v', digest=None)], None),
        (here, [release('0.4.45', 'v', browser_download_url='https://example.com/OpenAlive.apk')], None),
        (here, [release('0.4.45', 'v', name='Other-0.4.45-arm64-v8a.apk')], None),
    ]
    home = Path(os.environ.get('JAVA_HOME', '')) / 'bin'
    javac, java = (str(home / n) if os.environ.get('JAVA_HOME') and shutil.which(str(home / n)) else shutil.which(n) for n in ('javac', 'java'))
    with tempfile.TemporaryDirectory(prefix='openalive-updates-') as temporary:
        out = Path(temporary)
        for name, source in FILES.items():
            (out / name).parent.mkdir(parents=True, exist_ok=True)
            (out / name).write_text(source, encoding='utf8')
        (out / 'cases').write_text('\n'.join(v + '\t' + json.dumps(r) for v, r, _ in cases), encoding='utf8')
        subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(out), *(str(out / n) for n in FILES),
                        str(ROOT / 'app/java/org/aliveclean/UpdateRelease.java')], check=True)
        lines = subprocess.run([java, '-cp', str(out), 'org.aliveclean.UpdateTest', str(out / 'cases')], check=True,
                               stdout=subprocess.PIPE, text=True).stdout.splitlines()
    assert len(lines) == len(cases)
    for line, (installed, _, expected) in zip(lines, cases):
        assert line.split('|')[0] == (expected or 'none'), (installed, expected, line)
    assert lines[0].split('|')[1:] == ['1' * 64, SIGNER, new['assets'][1]['browser_download_url'], new['html_url'], '643000000']
    print('UPDATES_OK', len(cases))


if __name__ == '__main__':
    main()
