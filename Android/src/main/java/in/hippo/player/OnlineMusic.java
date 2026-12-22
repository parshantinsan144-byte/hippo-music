package in.hippo.player;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.lang.reflect.Method;
import java.util.ArrayList;

/** Bridge to the Winter-only Chaquopy module, kept optional for the base edition. */
final class OnlineMusic {
    static final class Song {
        final String id,title,artist,album,image;
        final long duration;
        Song(JSONObject o){
            id=o.optString("id"); title=o.optString("title","Untitled");
            artist=o.optString("artist","YouTube Music");
            album=o.optString("album","");
            image=o.optString("image");
            duration=o.optLong("duration",0);
        }
    }
    static final class Album {
        final String id,title,artist,image,year;
        final ArrayList<Song> tracks=new ArrayList<>();
        Album(JSONObject o){
            id=o.optString("id"); title=o.optString("title","Album");
            artist=o.optString("artist","Unknown Artist");
            image=o.optString("image");
            year=o.optString("year","");
            JSONArray list=o.optJSONArray("tracks");
            if(list!=null)for(int i=0;i<list.length();i++){
                JSONObject t=list.optJSONObject(i);
                if(t!=null)tracks.add(new Song(t));
            }
        }
    }
    private static Object call(Context context,String method,String value) throws Exception {
        Class<?> python=Class.forName("com.chaquo.python.Python");
        Class<?> platform=Class.forName("com.chaquo.python.android.AndroidPlatform");
        Object p;
        boolean started=(Boolean)python.getMethod("isStarted").invoke(null);
        if(!started){
            Object androidPlatform=platform.getConstructor(Context.class).newInstance(context);
            python.getMethod("start",Class.forName("com.chaquo.python.Python$Platform"))
                .invoke(null,androidPlatform);
        }
        p=python.getMethod("getInstance").invoke(null);
        Object module=python.getMethod("getModule",String.class).invoke(p,"ripple_search");
        Method callAttr=module.getClass().getMethod("callAttr",String.class,Object[].class);
        return callAttr.invoke(module,method,new Object[]{value});
    }
    static ArrayList<Song> search(Context context,String query) throws Exception {
        Object result=call(context,"search_json",query);
        JSONArray json=new JSONArray(result.toString());
        ArrayList<Song> songs=new ArrayList<>();
        for(int i=0;i<json.length();i++)songs.add(new Song(json.getJSONObject(i)));
        return songs;
    }
    static ArrayList<Album> searchAlbums(Context context,String query) throws Exception {
        Object result=call(context,"search_albums_json",query);
        JSONArray json=new JSONArray(result.toString());
        ArrayList<Album> albums=new ArrayList<>();
        for(int i=0;i<json.length();i++)albums.add(new Album(json.getJSONObject(i)));
        return albums;
    }
    static Album albumTracks(Context context,String browseId) throws Exception {
        Object result=call(context,"album_tracks_json",browseId);
        return new Album(new JSONObject(result.toString()));
    }
    static String audioUrl(Context context,String id) throws Exception {
        String url=call(context,"audio_url",id).toString();
        if(!url.startsWith("https://"))throw new IllegalStateException("Unsafe audio URL");
        return url;
    }
    private OnlineMusic(){}
}
