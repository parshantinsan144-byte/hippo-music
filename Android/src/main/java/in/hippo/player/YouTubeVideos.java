package in.hippo.player;

import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;

/** Public video search through YouTube Data API v3. Playback stays in YouTube's embed player. */
final class YouTubeVideos {
    private static final String API_BASE_URL="https://echoform-video-api.onrender.com";
    static final class Video {
        final String id,title,channel,thumbnail;
        Video(String id,String title,String channel,String thumbnail){
            this.id=id;this.title=title;this.channel=channel;this.thumbnail=thumbnail;
        }
        String embedUrl(){return "https://www.youtube-nocookie.com/embed/"+id;}
    }
    static ArrayList<Video> search(String query) throws Exception {
        Uri uri=Uri.parse(API_BASE_URL+"/api/videos").buildUpon()
            .appendQueryParameter("q",query).build();
        HttpURLConnection connection=(HttpURLConnection)new URL(uri.toString()).openConnection();
        connection.setConnectTimeout(15000);connection.setReadTimeout(60000);
        connection.setRequestMethod("GET");
        try{
            int status=connection.getResponseCode();
            if(status!=200)throw new IllegalStateException("Video search HTTP "+status);
            StringBuilder body=new StringBuilder();
            try(java.io.BufferedReader reader=new java.io.BufferedReader(
                new java.io.InputStreamReader(connection.getInputStream(),java.nio.charset.StandardCharsets.UTF_8))){
                String line;while((line=reader.readLine())!=null)body.append(line);
            }
            JSONObject response=new JSONObject(body.toString());
            JSONArray items=response.optJSONArray("videos");
            ArrayList<Video> videos=new ArrayList<>();
            if(items==null)return videos;
            for(int i=0;i<items.length()&&videos.size()<10;i++){
                JSONObject item=items.optJSONObject(i);if(item==null)continue;
                String videoId=item.optString("id","");
                if(!videoId.matches("[A-Za-z0-9_-]{11}"))continue;
                videos.add(new Video(videoId,item.optString("title","Video"),
                    item.optString("channel","YouTube"),item.optString("thumbnail","")));
            }
            return videos;
        }finally{connection.disconnect();}
    }
    private YouTubeVideos(){}
}
