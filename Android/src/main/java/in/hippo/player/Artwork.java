package in.hippo.player;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadataRetriever;
import android.media.ThumbnailUtils;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.util.Size;
import android.widget.ImageView;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.ByteArrayOutputStream;

// All view binding, cache accounting and request coalescing run on the main thread.
// The workers use local URIs only and never write into the user's media.
final class Artwork {
    private static final int EDGE=384;
    private final Context context;
    private final Bitmap audioDefault,videoDefault;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService workers=Executors.newFixedThreadPool(3);
    private final HashMap<String,Long> revisions=new HashMap<>();
    private final HashMap<String,ArrayList<WeakReference<ImageView>>> waiting=new HashMap<>();
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(16*1024*1024){
        @Override protected int sizeOf(String k,Bitmap b){
            return b==audioDefault||b==videoDefault?4096:b.getAllocationByteCount();
        }
    };
    private volatile boolean closed;

    Artwork(Context app){
        context=app.getApplicationContext();
        audioDefault=render(R.drawable.audio_default);
        videoDefault=render(R.drawable.video_default);
    }
    private Bitmap render(int resource){
        Drawable vector=context.getDrawable(resource);
        Bitmap result=Bitmap.createBitmap(EDGE,EDGE,Bitmap.Config.ARGB_8888);
        vector.setBounds(0,0,EDGE,EDGE);
        vector.draw(new Canvas(result));
        return result;
    }
    void index(List<Library.Entry> entries){
        revisions.clear();
        for(Library.Entry e:entries)revisions.put(e.uri,e.revision);
    }
    void bind(ImageView target,MediaItem item,Bitmap bundled){
        String id=item.mediaId;
        if(bundled!=null){
            target.setTag(id);target.setImageBitmap(bundled);return;
        }
        boolean movie=item.mediaMetadata.mediaType==MediaMetadata.MEDIA_TYPE_VIDEO;
        String key=id+"#"+revisions.getOrDefault(id,0L);
        Bitmap cached=cache.get(key);
        if(key.equals(target.getTag())&&(cached!=null||waiting.containsKey(key)))return;
        target.setTag(key);
        if(cached!=null){target.setImageBitmap(cached);return;}
        Bitmap fallback=movie?videoDefault:audioDefault;
        target.setImageBitmap(fallback);
        ArrayList<WeakReference<ImageView>> listeners=waiting.get(key);
        if(listeners!=null){listeners.add(new WeakReference<>(target));return;}
        listeners=new ArrayList<>();
        listeners.add(new WeakReference<>(target));waiting.put(key,listeners);
        workers.execute(()->{
            if(closed)return;
            Uri artwork=item.mediaMetadata.artworkUri;
            Uri source=artwork!=null&&"https".equals(artwork.getScheme())?artwork:Uri.parse(id);
            Bitmap result=read(source,movie);
            if(!closed)ui.post(()->complete(key,result!=null?result:fallback));
        });
    }
    private void complete(String key,Bitmap picture){
        if(closed)return;
        cache.put(key,picture);
        List<WeakReference<ImageView>> views=waiting.remove(key);
        if(views==null)return;
        for(WeakReference<ImageView> ref:views){
            ImageView view=ref.get();
            if(view!=null&&key.equals(view.getTag()))view.setImageBitmap(picture);
        }
    }
    private Bitmap decode(byte[] data){
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(data,0,data.length,options);
        options.inJustDecodeBounds=false;options.inSampleSize=1;
        while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>EDGE*2)
            options.inSampleSize*=2;
        return BitmapFactory.decodeByteArray(data,0,data.length,options);
    }
    private Bitmap read(Uri uri,boolean movie){
        if("https".equals(uri.getScheme())){
            HttpURLConnection connection=null;
            try{
                connection=(HttpURLConnection)new URL(uri.toString()).openConnection();
                connection.setConnectTimeout(7000);connection.setReadTimeout(7000);
                connection.setInstanceFollowRedirects(true);
                try(java.io.InputStream input=connection.getInputStream();ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
                    byte[] buffer=new byte[8192];int count,total=0;
                    while((count=input.read(buffer))!=-1&&total<5*1024*1024){bytes.write(buffer,0,count);total+=count;}
                    Bitmap image=decode(bytes.toByteArray());
                    if(image!=null)return square(image);
                }
            }catch(Exception ignored){return null;}
            finally{if(connection!=null)connection.disconnect();}
            return null;
        }
        boolean asset="asset".equals(uri.getScheme());
        MediaMetadataRetriever r=new MediaMetadataRetriever();
        try{
            boolean opened=false;
            try{
                if(asset){
                    try(AssetFileDescriptor fd=context.getAssets().openFd(uri.getLastPathSegment())){
                        r.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
                    }
                }else r.setDataSource(context,uri);
                opened=true;
                byte[] cover=r.getEmbeddedPicture();
                if(cover!=null){
                    Bitmap image=decode(cover);
                    if(image!=null)return square(image);
                }
            }catch(Exception ignored){ /* Another decoder may support this container. */ }
            if(!asset&&Build.VERSION.SDK_INT>=29){
                try{
                    Bitmap b=context.getContentResolver().loadThumbnail(uri,new Size(EDGE,EDGE),null);
                    if(b!=null)return square(b);
                }catch(Exception ignored){ /* A missing thumbnail is normal. */ }
            }
            if(movie&&opened){
                String duration=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                long frameUs=duration==null?-1:Math.min(2000000L,Long.parseLong(duration)*250L);
                Bitmap frame=Build.VERSION.SDK_INT>=27?
                    r.getScaledFrameAtTime(frameUs,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,480,480):
                    r.getFrameAtTime(frameUs,MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                if(frame!=null)return square(frame);
            }
        }catch(Exception ignored){ /* File removed, unsupported or unavailable. */ }
        finally{try{r.release();}catch(Exception ignored){}}
        return null;
    }
    private Bitmap square(Bitmap image){
        return ThumbnailUtils.extractThumbnail(image,EDGE,EDGE);
    }
    void close(){
        closed=true;workers.shutdownNow();ui.removeCallbacksAndMessages(null);
        waiting.clear();cache.evictAll();
    }
}
