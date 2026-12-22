package in.hippo.player;
import android.app.PendingIntent;
import android.content.*;
import android.net.Uri;
import java.io.IOException;
import androidx.media3.common.*;
import androidx.media3.common.audio.*;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.ResolvingDataSource;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.session.*;
import java.nio.ByteBuffer;

public final class Playback extends MediaSessionService {
    static volatile int[] gain=new int[11];
    static volatile Engine analyser;
    private MediaSession session;
    private ExoPlayer player;

    static int[] settings(SharedPreferences p){
        int[] values=new int[11];
        for(int i=0;i<11;i++) values[i]=p.getInt("g"+i,0);
        return values;
    }

    static final class Processor extends BaseAudioProcessor {
        private Engine engine;
        @Override protected AudioFormat onConfigure(AudioFormat f){
            return f.encoding==C.ENCODING_PCM_16BIT?f:AudioFormat.NOT_SET;
        }
        @Override protected void onFlush(){
            engine=inputAudioFormat.sampleRate>0?new Engine(inputAudioFormat.sampleRate,inputAudioFormat.channelCount):null;
            analyser=engine;
        }
        @Override public void queueInput(ByteBuffer data){
            ByteBuffer out=replaceOutputBuffer(data.remaining());
            engine.process(data,out,gain);
            out.flip();
        }
    }

    @Override public void onCreate(){
        super.onCreate();
        SharedPreferences prefs=getSharedPreferences("player",0);
        gain=prefs.getBoolean("enabled",true)?settings(prefs):new int[11];
        DefaultRenderersFactory factory=new DefaultRenderersFactory(this){
            @Override protected AudioSink buildAudioSink(Context c,boolean floating,boolean params){
                return new DefaultAudioSink.Builder(c)
                    .setAudioProcessors(new AudioProcessor[]{new Processor()}).build();
            }
        };
        ResolvingDataSource.Factory streams=new ResolvingDataSource.Factory(
            new DefaultDataSource.Factory(this),data->{
                Uri uri=data.uri;
                if(!"ripple".equals(uri.getScheme()))return data;
                String id=uri.getLastPathSegment();
                try{return data.buildUpon().setUri(Uri.parse(OnlineMusic.audioUrl(this,id))).build();}
                catch(Exception error){throw new IOException("Audio unavailable",error);}
            });
        player=new ExoPlayer.Builder(this,factory)
            .setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(streams)).build();
        player.setAudioAttributes(AudioAttributes.DEFAULT,true);
        player.setHandleAudioBecomingNoisy(true);
        player.setRepeatMode(Player.REPEAT_MODE_ALL);
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
        session=new MediaSession.Builder(this,player).setSessionActivity(open).build();
    }
    @Override public MediaSession onGetSession(MediaSession.ControllerInfo caller){return session;}
    @Override public void onDestroy(){
        session.release();player.release();analyser=null;
        super.onDestroy();
    }
}

