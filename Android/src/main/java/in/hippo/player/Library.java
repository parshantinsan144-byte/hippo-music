package in.hippo.player;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import java.util.*;
import java.util.concurrent.*;
import static android.Manifest.permission.*;

final class Library {

    static final class Entry {
        String uri,title,artist,album;
        boolean video;
        long date,revision;
    }
    private final Main owner;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private boolean started;
    private int generation;
    private final Runnable scan=this::refresh;
    private final ContentObserver changes=new ContentObserver(main){
        @Override public void onChange(boolean self){if(started)schedule(900);}
    };
    Library(Main owner){this.owner=owner;}
    boolean granted(String name){return owner.checkSelfPermission(name)==0;}
    boolean audio(){return granted(Build.VERSION.SDK_INT>=33?READ_MEDIA_AUDIO:READ_EXTERNAL_STORAGE);}
    boolean video(){return granted(Build.VERSION.SDK_INT>=33?READ_MEDIA_VIDEO:READ_EXTERNAL_STORAGE);}
    boolean partial(){return Build.VERSION.SDK_INT>=34&&granted(READ_MEDIA_VISUAL_USER_SELECTED)&&!video();}
    void start(){
        if(started)return;
        started=true;
        try{owner.getContentResolver().registerContentObserver(Uri.parse("content://media"),true,changes);}
        catch(SecurityException ignored){}
        schedule(0);
    }
    void stop(){
        started=false;generation++;main.removeCallbacks(scan);
        owner.getContentResolver().unregisterContentObserver(changes);
    }
    void close(){stop();worker.shutdownNow();}
    void schedule(long delay){
        main.removeCallbacks(scan);
        if(started)main.postDelayed(scan,delay);
    }
    private void refresh(){
        int token=++generation;
        // Scoped storage filters MediaStore rows to those already visible to Hippo.
        boolean music=Build.VERSION.SDK_INT>=29||audio(),movies=Build.VERSION.SDK_INT>=29||video()||partial();
        worker.execute(()->{
            ArrayList<Entry> found=new ArrayList<>();
            HashSet<String> missing=new HashSet<>();
            for(int i=0;i<owner.prefs.getInt("count",0);i++){
                String id=owner.prefs.getString("uri"+i,"");
                if(id.isEmpty())continue;
                Uri uri=Uri.parse(id);
                try(Cursor c=owner.getContentResolver().query(uri,new String[]{"_display_name"},null,null,null)){
                    if(c!=null&&!c.moveToFirst())missing.add(id);
                }catch(SecurityException|IllegalArgumentException ex){missing.add(id);}
                catch(RuntimeException ignored){}
            }
            if(music)read(found,false);
            if(movies)read(found,true);
            found.sort((a,b)->Long.compare(b.date,a.date));
            main.post(()->{
                if(started&&token==generation&&!owner.isDestroyed())owner.merge(found,missing);
            });
        });
    }
    private void read(ArrayList<Entry> found,boolean video){
        Uri base=video?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] fields=video
            ?new String[]{"_id","title","_display_name","date_added","artist","date_modified","_size"}
            :new String[]{"_id","title","_display_name","date_added","artist","date_modified","_size","album"};
        try(Cursor c=owner.getContentResolver().query(base,fields,"_size > 0",null,"_id DESC")){
            while(c!=null&&c.moveToNext()&&!Thread.currentThread().isInterrupted()){
                Entry e=new Entry();
                e.uri=ContentUris.withAppendedId(base,c.getLong(0)).toString();
                e.title=c.getString(1);e.artist=c.getString(4);e.date=c.getLong(3);e.video=video;
                e.revision=31L*c.getLong(5)+c.getLong(6);
                e.album=video?"Videos":c.getString(7);
                if(e.album==null||e.album.trim().isEmpty()||e.album.equals("<unknown>"))e.album=video?"Videos":"Single";
                if(e.title==null||e.title.trim().isEmpty())e.title=c.getString(2);
                if(e.title==null)e.title="Untitled";
                if(e.artist==null||e.artist.isEmpty()||e.artist.equals("<unknown>"))e.artist=video?"Video":"Audio";
                found.add(e);
            }
        }catch(SecurityException unavailable){
            // No permission prompts. Other sources and bundled tracks remain available.
        }catch(RuntimeException ex){
            main.post(()->{if(started)owner.toast(video?"Video scan unavailable":"Audio scan unavailable");});
        }
    }
}


