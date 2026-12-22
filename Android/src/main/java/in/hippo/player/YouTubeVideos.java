package in.hippo.player;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.security.MessageDigest;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Locale;

/** Public video search through YouTube Data API v3. Playback stays in YouTube's embed player. */
final class YouTubeVideos {
    static final class Video {
        final String id,title,channel,thumbnail;
        Video(String id,String title,String channel,String thumbnail){
            this.id=id;this.title=title;this.channel=channel;this.thumbnail=thumbnail;
        }
        String embedUrl(){return "https://www.youtube-nocookie.com/embed/"+id;}
    }
    static ArrayList<Video> search(Context context,String query,String key) throws Exception {
        Uri uri=Uri.parse("https://www.googleapis.com/youtube/v3/search").buildUpon()
            .appendQueryParameter("part","snippet").appendQueryParameter("type","video")
            .appendQueryParameter("maxResults","10").appendQueryParameter("q",query)
            .appendQueryParameter("key",key).build();
        HttpURLConnection connection=(HttpURLConnection)new URL(uri.toString()).openConnection();
        connection.setConnectTimeout(7000);connection.setReadTimeout(12000);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("X-Android-Package",context.getPackageName());
        connection.setRequestProperty("X-Android-Cert",signingCertificateSha1(context));
        try{
            int status=connection.getResponseCode();
            if(status!=200)throw new IllegalStateException("YouTube search HTTP "+status);
            StringBuilder body=new StringBuilder();
            try(java.io.BufferedReader reader=new java.io.BufferedReader(
                new java.io.InputStreamReader(connection.getInputStream(),java.nio.charset.StandardCharsets.UTF_8))){
                String line;while((line=reader.readLine())!=null)body.append(line);
            }
            JSONObject response=new JSONObject(body.toString());
            JSONArray items=response.optJSONArray("items");
            ArrayList<Video> videos=new ArrayList<>();
            if(items==null)return videos;
            for(int i=0;i<items.length()&&videos.size()<10;i++){
                JSONObject item=items.optJSONObject(i);if(item==null)continue;
                JSONObject id=item.optJSONObject("id"),snippet=item.optJSONObject("snippet");
                if(id==null||snippet==null)continue;
                String videoId=id.optString("videoId","");
                if(!videoId.matches("[A-Za-z0-9_-]{11}"))continue;
                JSONObject thumbnails=snippet.optJSONObject("thumbnails");
                JSONObject thumb=thumbnails==null?null:thumbnails.optJSONObject("medium");
                if(thumb==null&&thumbnails!=null)thumb=thumbnails.optJSONObject("default");
                String image=thumb==null?"":thumb.optString("url","");
                videos.add(new Video(videoId,snippet.optString("title","Video"),
                    snippet.optString("channelTitle","YouTube"),image));
            }
            return videos;
        }finally{connection.disconnect();}
    }
    @SuppressWarnings("deprecation")
    private static String signingCertificateSha1(Context context) throws Exception {
        PackageManager pm=context.getPackageManager();
        PackageInfo info;
        if(Build.VERSION.SDK_INT>=28){
            info=pm.getPackageInfo(context.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
            Signature[] signatures=info.signingInfo.getApkContentsSigners();
            return fingerprint(signatures[0].toByteArray());
        }
        info=pm.getPackageInfo(context.getPackageName(),PackageManager.GET_SIGNATURES);
        return fingerprint(info.signatures[0].toByteArray());
    }
    private static String fingerprint(byte[] certificate) throws Exception {
        byte[] digest=MessageDigest.getInstance("SHA-1").digest(certificate);
        StringBuilder out=new StringBuilder(digest.length*3-1);
        for(byte b:digest){
            if(out.length()>0)out.append(':');
            out.append(String.format(Locale.ROOT,"%02X",b&0xff));
        }
        return out.toString();
    }
    private YouTubeVideos(){}
}
