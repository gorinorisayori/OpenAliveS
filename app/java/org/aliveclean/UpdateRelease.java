package org.aliveclean;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** One published build, read from the release list of this fork. */
final class UpdateRelease {
    private static final Pattern APK=Pattern.compile("OpenAlive-([0-9][0-9A-Za-z.-]*)-arm64-v8a\\.apk");
    private static final Pattern SIGNER=Pattern.compile("(?im)^Signer SHA-256: `?([0-9a-f]{64})`?\\s*$");
    private static final String DOWNLOADS="https://github.com/gorinorisayori/OpenAliveS/releases/";
    final String version,file,url,page,sha256,signer;
    final long size;
    private UpdateRelease(String version,String file,String url,String page,String sha256,String signer,long size){
        this.version=version;this.file=file;this.url=url;this.page=page;this.sha256=sha256;this.signer=signer;this.size=size;
    }

    /** The newest release above the installed version, or null. Incomplete releases are ignored. */
    static UpdateRelease newest(String releases,String installed)throws JSONException{
        UpdateRelease best=null;JSONArray list=new JSONArray(releases);
        for(int i=0;i<list.length();i++){
            JSONObject release=list.getJSONObject(i);JSONArray assets=release.optJSONArray("assets");
            if(release.optBoolean("draft")||assets==null)continue;
            for(int a=0;a<assets.length();a++){
                JSONObject asset=assets.getJSONObject(a);Matcher name=APK.matcher(asset.optString("name"));
                String digest=asset.optString("digest"),url=asset.optString("browser_download_url"),page=release.optString("html_url");
                if(!name.matches()||!"uploaded".equals(asset.optString("state"))||!digest.matches("sha256:[0-9a-f]{64}")
                        ||!url.startsWith(DOWNLOADS)||!page.startsWith(DOWNLOADS))continue;
                String version=name.group(1);
                if(compare(version,best==null?installed:best.version)<=0)continue;
                Matcher signer=SIGNER.matcher(release.optString("body"));
                best=new UpdateRelease(version,name.group(),url,page,digest.substring(7),signer.find()?signer.group(1).toLowerCase(java.util.Locale.ROOT):"",asset.optLong("size"));
            }
        }
        return best;
    }
    /** Compares the numbers in order, so samsung.10 is newer than samsung.9. */
    static int compare(String a,String b){
        String[] left=numbers(a),right=numbers(b);
        for(int i=0;i<Math.max(left.length,right.length);i++){
            int order=new java.math.BigInteger(i<left.length?left[i]:"0").compareTo(new java.math.BigInteger(i<right.length?right[i]:"0"));
            if(order!=0)return order;
        }
        return 0;
    }
    private static String[] numbers(String version){
        String digits=version.replaceAll("[^0-9]+"," ").trim();return digits.isEmpty()?new String[0]:digits.split(" ");
    }
}
