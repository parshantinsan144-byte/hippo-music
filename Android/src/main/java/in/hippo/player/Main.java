package in.hippo.player;
import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.content.res.*;
import android.os.*;
import android.net.Uri;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.text.InputType;

import android.util.Rational;
import androidx.media3.common.*;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.*;
import static android.view.Gravity.*;
import static android.view.View.*;

public final class Main extends Mixer {
    final ArrayList<MediaItem> songs=new ArrayList<>();
    final ArrayList<Bitmap> art=new ArrayList<>();
    Artwork pictures;
    final int[] colors={ORANGE,0xff62aaff,0xffbb98ff,0xffff5050,0xff42e5dc,0xffcdea42};
    final Handler handler=new Handler(Looper.getMainLooper());
    final java.util.concurrent.ExecutorService onlineWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    final ArrayList<OnlineMusic.Song> onlineResults=new ArrayList<>();
    MediaController player;
    ListenableFuture<MediaController> connection;
    LinearLayout sheet,deck,handle;
    View shade;
    FrameLayout stage;
    FrameLayout homePanel;
    FrameLayout youtubeOverlay;
    WebView youtubeWebView;
    BrowserViews browser;
    static final int SCREEN_HOME=0,SCREEN_SEARCH=1,SCREEN_ALBUM=2,SCREEN_PLAYER=3;
    int screen=SCREEN_HOME;
    int dataVersion=0;
    int lastAccent=0;
    int lastAppliedPlayerAccent=0;
    int lastLayoutScreen=-1;
    ImageView stageCover;
    LinearLayout stagePager;
    View stageDotPhoto,stageDotVis;
    TextView stageLblPhoto,stageLblVis;
    boolean stageShowVisualizer=false;
    float stageDragStartX,stageDragStartY;
    boolean stageDragging=false;
    final ArrayList<Integer> screenStack=new ArrayList<>();
    Space space;
    GpuSpace gpu;
    boolean useGpu,foreground;
    float fastRate;
    TextureView video;
    ImageView cover,mini;
    TextView dockLabel;
    Icon dockArrow;
    Icon homeArrow;
    TextView track,artist,dockTitle,clock,end,mode;
    Icon mark,play,smallPlay,pip,like,shuffle,repeat,expand,homeSearch;
    TrackList list;
    final HashMap<String,Integer> palette=new HashMap<>();
    boolean moving;
    SeekBar seek;
    boolean opened,full,dragging;
    float start,startX,origin;
    boolean dockDragged,dockCancelled;
    int dockNext=C.INDEX_UNSET,pressedNext;
    final Library library=new Library(this);
    final ArrayList<Integer> shown=new ArrayList<>();
    final ArrayList<MediaItem> baseItems=new ArrayList<>();
    final TextView[] filters=new TextView[4];
    TextView libraryStatus;
    TextView homeMiniTitle,homeMiniArtist;
    ImageView homeMiniArt;
    Icon homeMiniPlay;
    EditText search;
    String onlineQuery="";
    final Runnable delayedOnlineSearch=()->{if(search!=null)searchOnline(search.getText().toString().trim());};
    int filter;
    boolean followPlayback;
    String libraryTrackId;
    boolean ready;
    boolean mediaAccessChosen;
    boolean homeVisible=true;
    boolean youtubeKeyPromptShowing;
    void restoreOrder(){
        palette.clear();
        for(int i=0;i<songs.size();i++)palette.put(songs.get(i).mediaId,colors[i%colors.length]);
        // Keep the original library order (local files before bundled demos).
        Collections.rotate(songs,-art.size());
        String order=prefs.getString("trackOrder","");
        if(order.isEmpty())return;
        HashMap<String,Integer> rank=new HashMap<>();
        for(String id:order.split("\n"))rank.put(id,rank.size());
        songs.sort(Comparator.comparingInt(m->rank.getOrDefault(m.mediaId,-1)));
    }
    void moveTrack(int from,int to){
        if(!ready||player==null||!player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                ||player.getMediaItemCount()!=songs.size()||from==to)return;
        int first=list.getFirstVisiblePosition(),top=list.getChildAt(0).getTop();
        MediaItem playing=songs.get(selected);
        followPlayback=false;
        moving=true;
        try{
            TrackOrder.move(shown,from,to,(src,dst)->{
                player.moveMediaItem(src,dst);
                songs.add(dst,songs.remove(src));
            });
        }finally{moving=false;}
        selected=songs.indexOf(playing);
        dataVersion++;
        StringBuilder order=new StringBuilder();
        for(MediaItem item:songs)order.append(item.mediaId).append('\n');
        prefs.edit().putString("trackOrder",order.toString()).apply();
        rebuild();refresh();
        list.setSelectionFromTop(first,top);
        list.announceForAccessibility("Moved to position "+(to+1));
    }
    void merge(ArrayList<Library.Entry> entries,Set<String> missing){
        pictures.index(entries);
        ArrayList<MediaItem> before=new ArrayList<>(songs);
        songs.clear();
        HashSet<String> ids=new HashSet<>();
        for(MediaItem m:baseItems){
            if(missing.contains(m.mediaId))continue;
            songs.add(m);
            String uri=m.mediaId;
            if(uri.startsWith("content://com.android.providers.media.documents/")){
                String last=Uri.parse(uri).getLastPathSegment();
                if(last!=null)uri="content://media/external/"+last.replace(":","/media/");
            }
            ids.add(uri);
        }
        for(Library.Entry e:entries)if(ids.add(e.uri))song(e.uri,e.title,e.artist,e.album,e.video);
        restoreOrder();
        boolean changed=before.size()!=songs.size();
        for(int i=0;!changed&&i<songs.size();i++)
            changed=!before.get(i).mediaId.equals(songs.get(i).mediaId)||
                !before.get(i).mediaMetadata.equals(songs.get(i).mediaMetadata);
        if(player!=null&&(!ready||changed))syncPlayer();
        if(selected>=songs.size())selected=0;
        dataVersion++;
        rebuild();refresh();
    }
    void syncPlayer(){
        MediaItem now=player.getCurrentMediaItem();
        String uri=now!=null?now.mediaId:prefs.getString("current",songs.get(selected).mediaId);
        long pos=now!=null?player.getCurrentPosition():prefs.getLong("pos",0);
        int index=-1;
        boolean same=player.getMediaItemCount()==songs.size();
        for(int i=0;i<songs.size();i++){
            MediaItem item=songs.get(i);
            if(item.mediaId.equals(uri))index=i;
            if(same&&!player.getMediaItemAt(i).mediaId.equals(item.mediaId))same=false;
        }
        if(index<0){index=0;pos=0;player.pause();}
        selected=index;
        if(!same){
            player.setMediaItems(songs,index,pos);
            player.prepare();
        }
        ready=true;
    }
    void showPlayingTrack(){
        filter=movie()?2:1;
        // The text watcher rebuilds the list synchronously when we clear a stale query.
        if(search.length()>0)search.setText("");
        else applyLibraryFilter();
    }
    void applyLibraryFilter(){
        followPlayback=search.length()==0&&filter==(movie()?2:1);
        if(followPlayback)libraryTrackId=songs.get(selected).mediaId;
        rebuild();
        if(!followPlayback)list.setSelection(0);
    }
    void rebuild(){
        list.cancelDrag();
        shown.clear();
        String query=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        for(int i=0;i<songs.size();i++){
            MediaItem item=songs.get(i);
            boolean movie=item.mediaMetadata.mediaType==MediaMetadata.MEDIA_TYPE_VIDEO;
            if(filter==1&&movie||filter==2&&!movie||filter==3&&!prefs.getBoolean(item.mediaId,false))continue;
            if(!query.isEmpty()&&!(name(i)+" "+item.mediaMetadata.artist).toLowerCase(Locale.ROOT).contains(query))continue;
            shown.add(i);
        }
        if(!query.isEmpty()&&query.equals(onlineQuery))
            for(int i=0;i<onlineResults.size();i++)shown.add(-i-1);
        libraryStatus.setText(query.isEmpty()?"Library · "+shown.size():
            "Search · "+shown.size()+(query.equals(onlineQuery)?" results":""));

        for(int i=0;i<4;i++){
            filters[i].setBackground(pill(i==filter?ORANGE:SOFT,20));
            filters[i].setTextColor(i==filter?BG:WHITE);
        }
        ((BaseAdapter)list.getAdapter()).notifyDataSetChanged();
        if(followPlayback){
            int row=shown.indexOf(selected);
            if(row>=0)list.setSelectionFromTop(row,0);
        }
    }
    MediaItem rowItem(int row){
        if(row>=0)return songs.get(row);
        OnlineMusic.Song online=onlineResults.get(-row-1);
        return new MediaItem.Builder().setMediaId("ytmusic://"+online.id).setUri("https://music.youtube.com/watch?v="+online.id)
            .setMediaMetadata(new MediaMetadata.Builder().setTitle(online.title).setArtist(online.artist)
                .setAlbumTitle(online.album.isEmpty()?"YouTube Music":online.album)
                .setArtworkUri(online.image.isEmpty()?null:Uri.parse(online.image))
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC).setIsPlayable(true).build()).build();
    }
    void bindArt(ImageView target,MediaItem item){pictures.bind(target,item,null);}
    @Override protected void onStart(){super.onStart();if(mediaAccessChosen)library.start();}
    @Override protected void onResume(){
        super.onResume();
        foreground=true;
        watchPortrait();
        if(gpu!=null)gpu.onResume();
        Display display=getWindowManager().getDefaultDisplay();
        Display.Mode current=display.getMode();
        fastRate=0;
        for(Display.Mode candidate:display.getSupportedModes()){
            float rate=candidate.getRefreshRate();
            if(candidate.getPhysicalWidth()==current.getPhysicalWidth()&&
               candidate.getPhysicalHeight()==current.getPhysicalHeight()&&rate<=120.5f)
                fastRate=Math.max(fastRate,rate);
        }
        syncVisuals();
    }
    @Override protected void onPause(){
        list.cancelDrag();
        foreground=false;syncVisuals();
        watchPortrait();
        if(gpu!=null)gpu.onPause();
        super.onPause();
    }
    void syncVisuals(){
        if(space==null||isDestroyed())return;
        boolean visible=!movie()&&!isInPictureInPictureMode()&&stageShowVisualizer;
        boolean active=visible&&!homeVisible&&foreground&&player!=null&&player.isPlaying()
            &&!opened&&visualSheet==null&&mixer==null;
        WindowManager.LayoutParams attrs=getWindow().getAttributes();
        float rate=active?fastRate:0;
        if(attrs.preferredRefreshRate!=rate){
            attrs.preferredRefreshRate=rate;
            getWindow().setAttributes(attrs);
        }
        if(gpu!=null){
            gpu.setVisibility(useGpu&&visible?VISIBLE:GONE);
            gpu.sync(space.mode,accent,useGpu&&active,rate);
        }
        space.setVisibility(!useGpu&&visible?VISIBLE:GONE);
        space.playing(active&&!useGpu);
    }
    @Override void showMixer(){super.showMixer();syncVisuals();}
    @Override void closeMixer(){super.closeMixer();syncVisuals();}
    int selected;
    String[] titles={"Night Shift","Overdrive","Phase Shift","Redline","After Hours","Off Leash"};
    String[] artists={"Kairo","Neon District","VØLT","Juno West","Aeris","Riot Kid"};
    String[] demoAlbums={"Midnight Signals","Neon Visuals","Midnight Signals","Afterburn","Afterburn","Static Youth"};

    @Override public void onCreate(Bundle state){
        super.onCreate(state);fonts();prefs=getSharedPreferences("player",0);
        pictures=new Artwork(this);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(PANEL);
        try(java.io.InputStream input=getAssets().open("art.png")){
            Bitmap atlas=BitmapFactory.decodeStream(input);
            for(int i=0;i<6;i++){
                art.add(Bitmap.createBitmap(atlas,(i%3)*512,(i/3)*512,512,512));
                song("asset:///"+i+(i==1?".mp4":".mp3"),titles[i],artists[i],demoAlbums[i],i==1);
            }
        }catch(Exception e){throw new IllegalStateException(e);}
        for(int i=0;i<prefs.getInt("count",0);i++){
            song(prefs.getString("uri"+i,""),prefs.getString("name"+i,"Track"),
                prefs.getString("artist"+i,"Local file"),prefs.getString("album"+i,"Single"),prefs.getBoolean("video"+i,false));
        }
        selected=Math.min(songs.size()-1,prefs.getInt("selected",0));
        baseItems.addAll(songs);restoreOrder();build();rebuild();
        requestLibraryAccess();
        if(state==null&&android.animation.ValueAnimator.areAnimatorsEnabled()){
            FrameLayout content=findViewById(android.R.id.content);
            if(Build.VERSION.SDK_INT>=31){
                getSplashScreen().setOnExitAnimationListener(splash->{
                    if(!isFinishing()&&!isDestroyed())LaunchCut.show(content,mark);
                    splash.remove();
                });
            }else LaunchCut.show(content,mark);
        }
        connection=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,Playback.class))).buildAsync();
        connection.addListener(()->{
            if(isDestroyed())return;
            try{
                player=connection.get();
                if(player.getMediaItemCount()==0&&!prefs.getString("current","").startsWith("content://media/"))syncPlayer();
                library.schedule(0);
                player.setVideoTextureView(video);
                player.addListener(new Player.Listener(){
                    public void onEvents(Player p,Player.Events events){
                        if(moving)return;
                        boolean important=events.containsAny(
                            Player.EVENT_TIMELINE_CHANGED,
                            Player.EVENT_MEDIA_ITEM_TRANSITION,
                            Player.EVENT_IS_PLAYING_CHANGED,
                            Player.EVENT_PLAYBACK_STATE_CHANGED,
                            Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                            Player.EVENT_REPEAT_MODE_CHANGED,
                            Player.EVENT_MEDIA_METADATA_CHANGED);
                        if(!important)return;
                        if(events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)&&p.getCurrentMediaItem()!=null)
                            recordRecent(p.getCurrentMediaItem().mediaId);
                        refresh();
                    }
                    public void onPlayerError(PlaybackException error){toast("Audio unavailable or unable to play this file");}
                    public void onVideoSizeChanged(VideoSize size){fit();}
                });
                refresh();tick.run();
            }catch(Exception e){toast("Player unavailable");android.util.Log.e("Hippo","Player",e);}
        },handler::post);
    }
    void requestLibraryAccess(){
        new AlertDialog.Builder(this).setTitle("Access your media")
            .setMessage("Hippo can add audio and videos on this device to your library.")
            .setPositiveButton("Allow",(d,w)->{
                prefs.edit().putBoolean("mediaAccessAlways",true).apply();
                grantMediaAccess();
            })
            .setNegativeButton("Deny",(d,w)->{
                prefs.edit().putBoolean("mediaAccessAlways",false).apply();
                mediaAccessChosen=true;
            })
            .setNeutralButton("One-time access",(d,w)->grantMediaAccess())
            .setCancelable(false).show();
    }
    void grantMediaAccess(){
        String[] permissions=Build.VERSION.SDK_INT>=33
            ?new String[]{android.Manifest.permission.READ_MEDIA_AUDIO,android.Manifest.permission.READ_MEDIA_VIDEO}
            :new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE};
        ArrayList<String> missing=new ArrayList<>();
        for(String permission:permissions)if(checkSelfPermission(permission)!=0)missing.add(permission);
        if(missing.isEmpty()){mediaAccessChosen=true;library.start();return;}
        requestPermissions(missing.toArray(new String[0]),4102);
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results){
        super.onRequestPermissionsResult(requestCode,permissions,results);
        if(requestCode!=4102)return;
        mediaAccessChosen=true;
        if(prefs.getBoolean("mediaAccessAlways",false)&&results.length>0&&results[0]==0)
            library.start();
        else if(!prefs.getBoolean("mediaAccessAlways",false))library.start();
    }
    void song(String uri,String name,String by,String album,boolean movie){
        songs.add(new MediaItem.Builder().setMediaId(uri).setUri(uri)
          .setMediaMetadata(new MediaMetadata.Builder().setTitle(name).setArtist(by)
          .setAlbumTitle(album==null||album.trim().isEmpty()?(movie?"Videos":"Single"):album)
          .setIsPlayable(true)
          .setMediaType(movie?MediaMetadata.MEDIA_TYPE_VIDEO:MediaMetadata.MEDIA_TYPE_MUSIC).build()).build());
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    boolean movie(){return songs.get(selected).mediaMetadata.mediaType==MediaMetadata.MEDIA_TYPE_VIDEO;}
    String name(int i){return songs.get(i).mediaMetadata.title.toString();}
    void bindArt(ImageView target,int i){
        MediaItem item=songs.get(i);
        int demo=item.mediaId.startsWith("asset:///")?baseItems.indexOf(item):-1;
        pictures.bind(target,item,demo>=0&&demo<art.size()&&!item.mediaId.endsWith(".mp4")?art.get(demo):null);
    }
    @Override String mixerName(){return name(selected);}
    @Override String mixerArtist(){return songs.get(selected).mediaMetadata.artist.toString();}
    @Override void mixerArt(ImageView target){bindArt(target,selected);}
    @Override void mixerNext(){if(player!=null)player.seekToNextMediaItem();}
    @Override void toggle(){if(player!=null){if(player.isPlaying())player.pause();else{if(player.getPlaybackState()==Player.STATE_IDLE)player.prepare();player.play();}}}
    void recordRecent(String mediaId){
        if(mediaId==null||mediaId.isEmpty())return;
        ArrayList<String> ids=new ArrayList<>();
        ids.add(mediaId);
        String saved=prefs.getString("recentIds","");
        if(!saved.isEmpty())for(String id:saved.split("\n"))
            if(!id.isEmpty()&&!id.equals(mediaId)&&ids.size()<12)ids.add(id);
        prefs.edit().putString("recentIds",String.join("\n",ids)).apply();
        dataVersion++;
    }
    ArrayList<Integer> getRecentIndices(){
        ArrayList<Integer> out=new ArrayList<>();
        String saved=prefs.getString("recentIds","");
        if(!saved.isEmpty())for(String id:saved.split("\n")){
            for(int i=0;i<songs.size();i++){
                if(songs.get(i).mediaId.equals(id)&&!out.contains(i)){out.add(i);break;}
            }
            if(out.size()>=10)break;
        }
        if(out.size()<Math.min(6,songs.size())){
            for(int i=0;i<songs.size()&&out.size()<Math.min(10,songs.size());i++)
                if(!out.contains(i))out.add(i);
        }
        return out;
    }
    void openMusicSearch(){openSearchPage("",0);}
    FrameLayout safeArea;
    void updateInsets(WindowInsets insets){
        if(Build.VERSION.SDK_INT<30||safeArea==null||insets==null)return;
        if(cinema||isInPictureInPictureMode()){
            safeArea.setPadding(0,0,0,0);
            return;
        }
        Insets bars=insets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
        int bottom=Math.max(bars.bottom,insets.getInsets(WindowInsets.Type.ime()).bottom);
        safeArea.setPadding(bars.left,bars.top,bars.right,bottom);
    }
    void build(){
        safeArea=new FrameLayout(this);safeArea.setBackgroundColor(BG);
        root=layer(safeArea,new FrameLayout(this),F,F,CENTER);
        root.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            safeArea.setOnApplyWindowInsetsListener((v,insets)->{
                updateInsets(insets);
                return insets;
            });
        }
        setContentView(safeArea);
        deck=layer(root,line(true),F,F,CENTER);
        LinearLayout top=add(deck,line(false),F,54,0);
        gap(top,16);
        homeArrow=add(top,icon("Back",24,WHITE,this::popScreen),42,48,0);
        homeArrow.setContentDescription("Back");
        mark=add(top,icon("Hippo",42,ORANGE,null),44,F,0);
        flex(top);
        homeSearch=add(top,icon("Search",22,ORANGE,this::openMusicSearch),44,48,0);
        add(top,icon("Equalizer",24,ORANGE,this::showMixer),48,48,0);gap(top,10);
        final int stageSlop=ViewConfiguration.get(this).getScaledTouchSlop();
        stage=add(deck,new FrameLayout(this){
            @Override public boolean onInterceptTouchEvent(MotionEvent e){
                if(movie()||isInPictureInPictureMode())return false;
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        stageDragStartX=e.getRawX();
                        stageDragStartY=e.getRawY();
                        stageDragging=false;
                        return false;
                    case MotionEvent.ACTION_MOVE:
                        float dx=e.getRawX()-stageDragStartX;
                        float dy=e.getRawY()-stageDragStartY;
                        boolean wantSwipe=stageShowVisualizer?(dx>stageSlop&&dx>Math.abs(dy)*1.5f):(dx<-stageSlop&&Math.abs(dx)>Math.abs(dy)*1.1f);
                        if(wantSwipe){
                            stageDragging=true;
                            stageCover.animate().cancel();
                            stageCover.setVisibility(VISIBLE);
                            if(!stageShowVisualizer){
                                stageShowVisualizer=true;syncVisuals();stageShowVisualizer=false;
                            }
                            return true;
                        }
                        return false;
                }
                return false;
            }
        },F,0,1);
        video=layer(stage,new TextureView(this),F,F,CENTER);
        stage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{fit();fitStageCover();});
        space=layer(stage,new Space(this),F,F,CENTER);
        space.mode=Math.floorMod(prefs.getInt("mode",0),Space.NAMES.length);
        useGpu=getSystemService(ActivityManager.class).getDeviceConfigurationInfo().reqGlEsVersion>=0x30000;
        if(useGpu)gpu=layer(stage,new GpuSpace(this,()->{useGpu=false;syncVisuals();}),F,F,CENTER);
        stageCover=layer(stage,art(22),280,280,CENTER);
        stageCover.setElevation(dp(8));
        stagePager=layer(stage,line(false),W,32,BOTTOM|CENTER_HORIZONTAL);
        ((FrameLayout.LayoutParams)stagePager.getLayoutParams()).bottomMargin=dp(12);
        android.graphics.drawable.GradientDrawable pbg=pill(0xbb141418,16);
        pbg.setStroke(dp(1),0x33ffffff);
        stagePager.setBackground(pbg);
        stagePager.setPadding(dp(12),0,dp(12),0);
        stageLblPhoto=add(stagePager,label("Photo",11,accent),W,F,0);stageLblPhoto.setTypeface(bold);
        gap(stagePager,6);
        stageDotPhoto=add(stagePager,new View(this),14,6,0);stageDotPhoto.setBackground(pill(accent,3));
        gap(stagePager,5);
        stageDotVis=add(stagePager,new View(this),6,6,0);stageDotVis.setBackground(pill(0x66ffffff,3));
        gap(stagePager,6);
        stageLblVis=add(stagePager,label("Visualizer",11,MUTED),W,F,0);stageLblVis.setTypeface(bold);
        stagePager.setClickable(true);
        stagePager.setOnClickListener(v->setStageMode(!stageShowVisualizer,true));
        setupStageSwipe();
        videoTools=layer(stage,line(false),F,48,TOP);
        LinearLayout tools=videoTools;
        gap(tools,16);mode=add(tools,chip("",this::chooseVisual),W,40,0);
        flex(tools);
        sizing=add(tools,chip("Fill",()->{crop=!crop;showControls(true);fit();}),W,36,0);
        pip=add(tools,icon("PiP",23,WHITE,()->{
            try{if(!enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new Rational(16,9)).build()))toast("PiP unavailable");}
            catch(Exception e){toast("PiP unavailable");}
        }),46,46,0);
        expand=add(tools,icon("Expand",21,WHITE,this::toggleScreen),46,46,0);gap(tools,8);

        LinearLayout info=add(deck,line(false),F,82,0);
        gap(info,20);cover=add(info,art(12),62,62,0);
        ((LinearLayout.LayoutParams)cover.getLayoutParams()).setMarginEnd(dp(14));
        LinearLayout text=add(info,line(true),0,F,1);
        track=add(text,label("",34,WHITE),F,44,0);track.setTypeface(title);
        artist=add(text,label("",15,MUTED),F,24,0);
        like=add(info,icon("Like",24,WHITE,()->toggleLike(selected)),48,48,0);gap(info,12);
        LinearLayout bar=add(deck,line(false),F,44,0);
        gap(bar,15);clock=add(bar,label("0:00",12,MUTED),40,F,0);
        seek=add(bar,new SeekBar(this),0,F,1);seek.setMax(10000);
        end=add(bar,label("",12,MUTED),40,F,0);gap(bar,12);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int value,boolean user){
                if(user&&player!=null)clock.setText(time(player.getDuration()*value/10000));
            }
            public void onStartTrackingTouch(SeekBar s){dragging=true;}
            public void onStopTrackingTouch(SeekBar s){
                if(player!=null&&player.getDuration()>0)player.seekTo(player.getDuration()*s.getProgress()/10000);dragging=false;
            }
        });
        LinearLayout control=add(deck,line(false),F,84,0);
        shuffle=add(control,icon("Shuffle",22,MUTED,()->{if(player!=null)player.setShuffleModeEnabled(!player.getShuffleModeEnabled());}),0,F,1);
        add(control,icon("Previous",29,WHITE,()->{if(player!=null)player.seekToPreviousMediaItem();}),0,F,1);
        play=add(control,icon("Play",32,BG,this::toggle),66,66,0);
        play.setBackground(pill(accent,36));
        add(control,icon("Next",29,WHITE,()->{if(player!=null)player.seekToNextMediaItem();}),0,F,1);
        repeat=add(control,icon("Repeat",22,MUTED,()->{if(player!=null)player.setRepeatMode(player.getRepeatMode()==Player.REPEAT_MODE_ONE?Player.REPEAT_MODE_ALL:Player.REPEAT_MODE_ONE);}),0,F,1);
        gap(deck,100);
        buildOverlay();drawer();browser=new BrowserViews(this,root);homePanel=browser.homePanel;applyScreen();refresh();
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(b-t!=ob-ot||r-l!=or-ol){layout();position();}
        });
    }
    LinearLayout videoTools,overlay;
    TextView sizing,elapsed;
    Icon moviePlay;
    SeekBar movieSeek;

    boolean lastTiny,cinema,controlsVisible=true,crop,manualRotation,holdPortrait,wasRunning;
    OrientationEventListener upright;
    // After X, do not re-enter fullscreen while the user still holds the phone sideways.
    void watchPortrait(){
        if(!foreground||!holdPortrait||landscape()||isInPictureInPictureMode()){
            if(upright!=null)upright.disable();
            return;
        }
        if(upright==null)upright=new OrientationEventListener(this){
            @Override public void onOrientationChanged(int degrees){
                if(degrees==ORIENTATION_UNKNOWN||!holdPortrait||!foreground||landscape())return;
                if(degrees<=25||degrees>=335){
                    disable();
                    holdPortrait=false;
                    syncOrientation();
                }
            }
        };
        if(upright.canDetectOrientation())upright.enable();
    }
    final Runnable hideControls=()->showControls(false);

    void buildHome(){
        homePanel=layer(root,new FrameLayout(this),F,F,CENTER);
        homePanel.setBackgroundColor(BG);
        LinearLayout page=line(true);page.setPadding(dp(18),dp(8),dp(18),dp(8));
        homePanel.addView(page,new FrameLayout.LayoutParams(F,F));
        LinearLayout top=add(page,line(false),F,52,0);
        mark=add(top,icon("Hippo",34,ORANGE,null),38,42,0);
        TextView brand=add(top,label("HIPPO",20,WHITE),0,F,1);brand.setTypeface(bold);brand.setLetterSpacing(.08f);
        add(top,icon("Search",22,WHITE,this::openMusicSearch),44,46,0);
        add(top,icon("Equalizer",21,ORANGE,this::showMixer),44,46,0);

        ScrollView scroll=add(page,new ScrollView(this),F,0,1);
        scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content=line(true);scroll.addView(content,new ScrollView.LayoutParams(F,W));
        gap(content,8);
        LinearLayout discover=add(content,line(true),F,63,0);
        add(discover,label("Discover",29,WHITE),F,34,0).setTypeface(title);
        add(discover,label("New Music",29,ORANGE),F,34,0).setTypeface(title);
        TextView subtitle=add(content,label("Find your next favorite track",14,MUTED),F,24,0);
        subtitle.setPadding(dp(2),0,0,0);
        gap(content,12);

        FrameLayout hero=add(content,new FrameLayout(this),F,190,0);
        hero.setBackground(pill(SOFT,24));hero.setClipToOutline(true);
        ImageView heroArt=layer(hero,art(24),F,F,CENTER);bindArt(heroArt,selected);
        View shade=new View(this);
        shade.setBackground(new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xe00b0c0a,0x9e0b0c0a,0x160b0c0a}));
        layer(hero,shade,F,F,CENTER);
        LinearLayout heroText=layer(hero,line(true),W,F,START|CENTER_VERTICAL);
        heroText.setPadding(dp(18),dp(12),0,dp(12));
        add(heroText,label("YOUR NEXT FAVORITE",11,ORANGE),F,20,0).setTypeface(bold);
        TextView featured=add(heroText,label("Discover\nNew Music",25,WHITE),F,66,0);
        featured.setTypeface(bold);
        add(heroText,label("Explore fresh sounds",13,0xffdedee1),F,22,0);
        TextView explore=add(heroText,chip("▶   Explore now",this::openMusicSearch),W,38,0);
        explore.setTextColor(BG);explore.setBackground(pill(ORANGE,20));
        explore.setPadding(dp(13),0,dp(13),0);
        hero.setOnClickListener(v->openMusicSearch());

        gap(content,18);
        LinearLayout quickTitle=add(content,line(false),F,28,0);
        add(quickTitle,label("Explore",18,WHITE),0,F,1).setTypeface(bold);
        TextView browse=add(quickTitle,label("See all  ›",13,ORANGE),W,F,0);
        browse.setOnClickListener(v->openLibrary());
        LinearLayout quick=add(content,line(false),F,88,0);
        String[] names={"Top Charts","Mood","Genres","New Releases"};
        String[] symbols={"▥","☻","♫","✦"};
        String[] queries={"top songs", "chill music", "new music", "new releases"};
        for(int i=0;i<names.length;i++){
            final String query=queries[i];
            LinearLayout tile=add(quick,line(true),0,F,1);
            tile.setGravity(CENTER);tile.setBackground(pill(PANEL,16));tile.setClickable(true);
            TextView glyph=add(tile,label(symbols[i],24,ORANGE),F,39,0);glyph.setGravity(CENTER);
            TextView caption=add(tile,label(names[i],10,WHITE),F,19,0);caption.setGravity(CENTER);
            tile.setOnClickListener(v->openCategory(query));
            if(i<names.length-1)gap(quick,7);
        }

        gap(content,18);
        LinearLayout recentHeader=add(content,line(false),F,30,0);
        add(recentHeader,label("Recently Played",18,WHITE),0,F,1).setTypeface(bold);
        TextView seeAll=add(recentHeader,label("See all  ›",13,ORANGE),W,F,0);
        seeAll.setOnClickListener(v->openLibrary());
        int count=Math.min(4,songs.size());
        for(int row=0;row<count;row++){
            int index=row==0?selected:(row<=selected?row-1:row);
            if(index>=songs.size())index=row;
            final int trackIndex=index;
            LinearLayout recent=add(content,line(false),F,66,0);
            recent.setBackground(pill(PANEL,15));recent.setClickable(true);
            gap(recent,9);
            bindArt(add(recent,art(10),48,48,0),index);
            gap(recent,10);
            LinearLayout labels=add(recent,line(true),0,F,1);
            add(labels,label(name(index),14,WHITE),F,24,0).setTypeface(bold);
            add(labels,label(songs.get(index).mediaMetadata.artist.toString(),12,MUTED),F,19,0);
            add(recent,icon("Play",18,WHITE,null),38,42,0);gap(recent,7);
            recent.setOnClickListener(v->playFromHome(trackIndex));
            if(row<count-1)gap(content,7);
        }
        gap(content,12);

        LinearLayout mini=add(page,line(false),F,62,0);
        mini.setBackground(pill(PANEL,17));mini.setPadding(dp(10),dp(5),dp(9),dp(5));
        homeMiniArt=add(mini,art(9),48,48,0);gap(mini,10);
        LinearLayout miniText=add(mini,line(true),0,F,1);
        homeMiniTitle=add(miniText,label("",14,WHITE),F,23,0);homeMiniTitle.setTypeface(bold);
        homeMiniArtist=add(miniText,label("",11,MUTED),F,17,0);
        homeMiniPlay=add(mini,icon("Play",19,ORANGE,this::toggle),42,46,0);
        mini.setOnClickListener(v->showPlayer());
        homeMiniArt.setOnClickListener(v->showPlayer());
        homeMiniTitle.setOnClickListener(v->showPlayer());

        LinearLayout nav=add(page,line(false),F,51,0);
        addHomeNav(nav,"Home","⌂",()->showHome(),true);
        addHomeNav(nav,"Search","⌕",this::openMusicSearch,false);
        addHomeNav(nav,"Library","▤",this::openLibrary,false);
        addHomeNav(nav,"Mixer","≋",this::showMixer,false);
        updateHomeMini();
        if(browser!=null){
            if(screen==SCREEN_HOME)browser.refreshHome();
            else if(screen==SCREEN_SEARCH)browser.refreshSearch();
            else if(screen==SCREEN_ALBUM)browser.refreshAlbum();
        }
    }
    void addHomeNav(LinearLayout nav,String label,String glyph,Runnable action,boolean selectedTab){
        LinearLayout item=add(nav,line(true),0,F,1);item.setGravity(CENTER);item.setClickable(true);
        int color=selectedTab?ORANGE:MUTED;
        TextView icon=add(item,label(glyph,21,color),F,28,0);icon.setGravity(CENTER);
        TextView text=add(item,label(label,10,color),F,17,0);text.setGravity(CENTER);text.setTypeface(bold);
        item.setOnClickListener(v->action.run());
    }
    void applyScreen(){
        homeVisible=screen!=SCREEN_PLAYER;
        if(browser!=null){
            browser.homePanel.setVisibility(screen==SCREEN_HOME?VISIBLE:GONE);
            browser.searchPanel.setVisibility(screen==SCREEN_SEARCH?VISIBLE:GONE);
            browser.albumPanel.setVisibility(screen==SCREEN_ALBUM?VISIBLE:GONE);
            if(screen!=SCREEN_SEARCH)browser.hideKeyboard();
        }
        View show=screen==SCREEN_HOME?browser.homePanel:(screen==SCREEN_SEARCH?browser.searchPanel:(screen==SCREEN_ALBUM?browser.albumPanel:null));
        if(show!=null){
            show.setAlpha(0.75f);
            show.animate().alpha(1f).setDuration(140).start();
        }
        if(sheet!=null)sheet.setVisibility(screen==SCREEN_PLAYER&&!(full||cinema||isInPictureInPictureMode())||opened?VISIBLE:GONE);
        if(browser!=null)browser.syncState();
        lastLayoutScreen=screen;
        syncVisuals();
        if(screen==SCREEN_PLAYER){
            refresh();
            if(player!=null){handler.removeCallbacks(tick);handler.post(tick);}
        }
    }
    void showScreen(int next,boolean push){
        if(next==screen){applyScreen();return;}
        if(opened)slide(false);
        if(push){
            if(next==SCREEN_HOME)screenStack.clear();
            else screenStack.add(screen);
        }
        screen=next;
        applyScreen();
    }
    void showHomeScreen(){screenStack.clear();screen=SCREEN_HOME;applyScreen();}
    void showHome(){showHomeScreen();}
    void showPlayerScreen(){showScreen(SCREEN_PLAYER,true);}
    void showPlayer(){showPlayerScreen();}
    void showAlbumScreen(){showScreen(SCREEN_ALBUM,true);}
    void requestYouTubeApiKey(Runnable onSaved){
        if(youtubeKeyPromptShowing)return;
        youtubeKeyPromptShowing=true;
        EditText key=new EditText(this);
        key.setSingleLine(true);
        key.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setHint("YouTube Data API v3 key");
        key.setPadding(dp(14),dp(10),dp(14),dp(10));
        LinearLayout content=line(true);content.setPadding(dp(20),0,dp(20),0);
        add(content,label("Video search uses the official YouTube Data API. Restrict your key to YouTube Data API v3.",13,MUTED),F,54,0);
        add(content,key,F,48,0).setBackground(pill(PANEL,12));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Set up video search")
            .setView(content).setNegativeButton("Cancel",null)
            .setPositiveButton("Save",(d,w)->{
                String value=key.getText().toString().trim();
                if(value.length()<20){toast("That API key looks too short");return;}
                prefs.edit().putString("youtubeApiKey",value).apply();
                if(onSaved!=null)onSaved.run();
            }).create();
        dialog.setOnDismissListener(d->youtubeKeyPromptShowing=false);
        dialog.show();
    }
    void playYouTubeVideo(YouTubeVideos.Video selectedVideo){
        if(!selectedVideo.id.matches("[A-Za-z0-9_-]{11}"))return;
        if(player!=null)player.pause();
        showScreen(SCREEN_PLAYER,true);
        youtubeOverlay=layer(root,new FrameLayout(this),F,F,CENTER);
        youtubeOverlay.setBackgroundColor(Color.BLACK);
        youtubeWebView=new WebView(this);
        youtubeWebView.setBackgroundColor(Color.BLACK);
        WebSettings settings=youtubeWebView.getSettings();
        settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        youtubeOverlay.addView(youtubeWebView,new FrameLayout.LayoutParams(F,F,CENTER));
        LinearLayout titleBar=layer(youtubeOverlay,line(false),F,58,TOP);
        titleBar.setBackgroundColor(0xdd0c0c0e);gap(titleBar,14);
        add(titleBar,icon("Back",23,WHITE,()->closeYouTubeVideo(true)),44,50,0);
        TextView title=add(titleBar,label(selectedVideo.title,16,WHITE),0,F,1);
        title.setTypeface(bold);gap(titleBar,14);
        String id=selectedVideo.id;
        String html="<!doctype html><html><head><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"></head>"
            +"<body style=\"margin:0;background:#000\"><iframe style=\"position:absolute;inset:0;width:100%;height:100%;border:0\" "
            +"src=\"https://www.youtube-nocookie.com/embed/"+id+"?autoplay=1&playsinline=1&rel=0\" "
            +"allow=\"autoplay; encrypted-media; picture-in-picture; fullscreen\" allowfullscreen></iframe></body></html>";
        youtubeWebView.loadDataWithBaseURL("https://www.youtube-nocookie.com/",html,"text/html","UTF-8",null);
    }
    void closeYouTubeVideo(boolean returnToSearch){
        if(youtubeOverlay==null)return;
        if(youtubeWebView!=null){youtubeWebView.stopLoading();youtubeWebView.loadUrl("about:blank");youtubeWebView.destroy();youtubeWebView=null;}
        root.removeView(youtubeOverlay);youtubeOverlay=null;
        if(returnToSearch)popScreen();
    }
    void openSearchPage(String query,int tab){
        if(browser==null)return;
        showScreen(SCREEN_SEARCH,true);
        browser.prepareSearch(query,tab);
    }
    void popScreen(){
        if(!screenStack.isEmpty()){
            screen=screenStack.remove(screenStack.size()-1);
            applyScreen();
        }else if(screen!=SCREEN_HOME){
            showHomeScreen();
        }else{
            moveTaskToBack(true);
        }
    }
    void playFromBrowser(int index){
        if(index<0||index>=songs.size())return;
        selected=index;
        stageShowVisualizer=false;
        recordRecent(songs.get(index).mediaId);
        if(player!=null&&ready){
            player.seekTo(index,0);
            player.prepare();
            player.play();
        }
        showPlayerScreen();
    }
    void updateHomeMini(){
        if(browser!=null)browser.updateMiniPlayers();
    }
    void openCategory(String query){openSearchPage(query,0);}
    void openLibrary(){openSearchPage("",1);}
    void playFromHome(int index){playFromBrowser(index);}
    void buildOverlay(){
        overlay=layer(stage,line(false),F,60,BOTTOM);
        overlay.setBackgroundColor(0x99000000);
        gap(overlay,12);
        moviePlay=add(overlay,icon("Play",26,WHITE,this::toggle),48,48,0);
        elapsed=add(overlay,label("",13,WHITE),W,F,0);
        movieSeek=add(overlay,new SeekBar(this),0,F,1);
        movieSeek.setMax(10000);
        movieSeek.setProgressTintList(ColorStateList.valueOf(ORANGE));
        movieSeek.setThumbTintList(ColorStateList.valueOf(ORANGE));
        movieSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){dragging=true;handler.removeCallbacks(hideControls);}
            public void onProgressChanged(SeekBar s,int value,boolean user){
                if(user&&player!=null)elapsed.setText(time(player.getDuration()*value/10000));
            }
            public void onStopTrackingTouch(SeekBar s){
                if(player!=null&&player.getDuration()>0)player.seekTo(player.getDuration()*s.getProgress()/10000);
                dragging=false;showControls(true);
            }
        });
        gap(overlay,14);
        View taps=layer(stage,new View(this),F,F,CENTER);
        // Above the visualization, below the two control strips.
        taps.setContentDescription("Toggle video controls");
        taps.setOnClickListener(v->showControls(!controlsVisible));
        videoTools.bringToFront();overlay.bringToFront();
        taps.setTag("cinemaTouch");overlay.setVisibility(GONE);
    }
    void showControls(boolean visible){
        controlsVisible=visible;
        handler.removeCallbacks(hideControls);
        boolean tiny=isInPictureInPictureMode();
        overlay.setVisibility(cinema&&visible&&!tiny?VISIBLE:GONE);
        videoTools.setVisibility(!tiny&&(!cinema||visible)?VISIBLE:GONE);
        if(cinema&&visible&&player!=null&&player.isPlaying()&&!dragging)
            handler.postDelayed(hideControls,3000);
    }
    void toggleScreen(){
        if(cinema){
            full=false;
            manualRotation=false;
            holdPortrait=true;
        }else if(movie()){
            holdPortrait=false;
            manualRotation=true;
            full=true;
        }else full=!full;
        layout();
    }
    void syncOrientation(){
        // The manifest starts in portrait. Only video may override that default.
        int requested=ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
        if(!movie()){
            if(cinema||manualRotation)full=false;
            manualRotation=false;
            holdPortrait=false;
        }else if(manualRotation){
            requested=ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
        }else if(!holdPortrait){
            requested=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
        }
        if(getRequestedOrientation()!=requested)setRequestedOrientation(requested);
        watchPortrait();
    }
    boolean landscape(){
        return getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
    }
    @Override public void onConfigurationChanged(Configuration cfg){
        super.onConfigurationChanged(cfg);
        if(root!=null)root.post(this::layout);
    }
    void layout(){
        boolean tiny=isInPictureInPictureMode(),wide=landscape();
        if(!tiny)syncOrientation();
        boolean before=cinema;
        // Keep the full-size surface until Android has finished rotating to portrait.
        cinema=!tiny&&movie()&&(full||wide);
        boolean running=player!=null&&player.isPlaying();
        homeArrow.setVisibility(VISIBLE);
        if(before!=cinema){
            crop=false;
            if(cinema&&opened)slide(false);
            if(Build.VERSION.SDK_INT>=28){
                WindowManager.LayoutParams params=getWindow().getAttributes();
                params.layoutInDisplayCutoutMode=cinema?
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES:
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
                getWindow().setAttributes(params);
            }
            if(Build.VERSION.SDK_INT>=30){
                WindowInsetsController bars=getWindow().getInsetsController();
                if(bars!=null){
                    if(cinema){
                        bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                        bars.hide(WindowInsets.Type.systemBars());
                    }else{
                        bars.show(WindowInsets.Type.systemBars());
                    }
                }
            }else getWindow().getDecorView().setSystemUiVisibility(cinema?
                SYSTEM_UI_FLAG_FULLSCREEN|SYSTEM_UI_FLAG_HIDE_NAVIGATION|SYSTEM_UI_FLAG_IMMERSIVE_STICKY|
                SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|SYSTEM_UI_FLAG_LAYOUT_STABLE:0);
        }
        if(before!=cinema||lastTiny!=tiny){
            updateInsets(safeArea.getRootWindowInsets());
            safeArea.post(safeArea::requestApplyInsets);
        }
        boolean expanded=full||cinema||tiny;
        for(int i=0;i<deck.getChildCount();i++){
            View v=deck.getChildAt(i);
            v.setVisibility(v==stage||(!expanded&&(!wide||i==4||i==5))?VISIBLE:GONE);
        }
        stage.setBackgroundColor(cinema||tiny?Color.BLACK:Color.TRANSPARENT);
        stage.findViewWithTag("cinemaTouch").setVisibility(cinema?VISIBLE:GONE);
        videoTools.setBackgroundColor(cinema?0x88000000:Color.TRANSPARENT);
        boolean showAudio=!movie()&&!tiny;
        mode.setVisibility(showAudio?VISIBLE:GONE);
        if(stagePager!=null)stagePager.setVisibility(showAudio&&!expanded?VISIBLE:GONE);
        if(stageCover!=null){
            if(!showAudio||stageShowVisualizer){
                if(!stageDragging)stageCover.setVisibility(GONE);
            }else{
                stageCover.setVisibility(VISIBLE);
                stageCover.setTranslationX(0f);
                stageCover.setAlpha(1f);
                fitStageCover();
            }
        }
        updateStagePager();
        syncVisuals();
        if(showAudio){
            mode.setText(Space.NAMES[space.mode]+"  ▾");
            mode.setContentDescription("Visualizers, selected "+Space.NAMES[space.mode]);
        }else dismissVisuals();
        sizing.setVisibility(cinema?VISIBLE:GONE);
        moviePlay.set(running?"Pause":"Play");
        sheet.setVisibility(expanded||homeVisible&&!opened?GONE:VISIBLE);
        expand.set(cinema||full?"Close":"Expand");
        if(before!=cinema||wasRunning!=running||lastTiny!=tiny)showControls(true);
        lastTiny=tiny;
        wasRunning=running;
        fit();
    }
    String fittedId;
    void fit(){
        sizing.setText(crop?"Fit":"Fill");
        if(!movie()){
            video.setAlpha(0f);
            fittedId=null;
            return;
        }
        String id=songs.get(selected).mediaId;
        if(!id.equals(fittedId))video.setAlpha(0f);
        int width=stage.getWidth(),height=stage.getHeight();
        if(player==null||width<=0||height<=0)return;
        VideoSize size=player.getVideoSize();
        if(size.width<=0||size.height<=0)return;
        double aspect=(double)size.width*size.pixelWidthHeightRatio/size.height;
        if(size.unappliedRotationDegrees%180!=0)aspect=1/aspect;
        boolean fill=cinema&&crop;
        boolean byWidth=(aspect>=width/(double)height)!=fill;
        int w=byWidth?width:Math.max(1,(int)Math.round(height*aspect));
        int h=byWidth?Math.max(1,(int)Math.round(width/aspect)):height;
        // Size the actual surface. A TextureView transform can be reset on first attachment.
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)video.getLayoutParams();
        if(lp.width!=w||lp.height!=h){
            lp.width=w;lp.height=h;lp.gravity=CENTER;
            video.setLayoutParams(lp);
        }
        fittedId=id;
        video.setAlpha(1f);
    }
    void refresh(){
        if(ready&&player!=null&&player.getCurrentMediaItemIndex()>=0&&player.getCurrentMediaItemIndex()<songs.size())selected=player.getCurrentMediaItemIndex();
        if(opened&&followPlayback&&!songs.get(selected).mediaId.equals(libraryTrackId))showPlayingTrack();
        accent=palette.getOrDefault(songs.get(selected).mediaId,ORANGE);
        lastAccent=accent;
        boolean running=player!=null&&player.isPlaying();
        if(screen==SCREEN_PLAYER||opened){
            boolean playerAccentChanged=accent!=lastAppliedPlayerAccent;
            lastAppliedPlayerAccent=accent;
            cover.setVisibility(movie()?GONE:VISIBLE);
            if(!movie()){
                bindArt(cover,selected);
                if(stageCover!=null)bindArt(stageCover,selected);
            }
            track.setText(name(selected).toUpperCase(Locale.ROOT));artist.setText(songs.get(selected).mediaMetadata.artist);
            play.set(running?"Pause":"Play");
            play.tint(BG);
            if(playerAccentChanged||play.getBackground()==null){
                play.setBackground(pill(accent,36));
                seek.setProgressTintList(ColorStateList.valueOf(accent));
                seek.setThumbTintList(ColorStateList.valueOf(accent));
                mode.setTextColor(accent);
                if(!movie())space.color(accent);
                updateStagePager();
            }
            updateDock();
            boolean saved=prefs.getBoolean(songs.get(selected).mediaId,false);
            like.set(saved?"Liked":"Like");like.tint(saved?accent:WHITE);
            shuffle.tint(player!=null&&player.getShuffleModeEnabled()?accent:MUTED);
            repeat.tint(player!=null&&player.getRepeatMode()==1?accent:MUTED);
            video.setVisibility(movie()?VISIBLE:INVISIBLE);pip.setVisibility(movie()?VISIBLE:GONE);
            layout();
        }else if(lastLayoutScreen!=screen){
            layout();
            lastLayoutScreen=screen;
        }
        reacting=running;updateMixer();
        if(browser!=null)browser.syncState();
        if(opened)((BaseAdapter)list.getAdapter()).notifyDataSetChanged();
    }
    String time(long ms){long s=Math.max(ms,0)/1000;return (s/60)+":"+(s%60<10?"0":"")+s%60;}
    final Runnable tick=new Runnable(){
        public void run(){
            if(player==null||isDestroyed())return;
            if(!foreground||screen!=SCREEN_PLAYER){
                handler.postDelayed(this,1000);
                return;
            }
            if(movie()&&video.getAlpha()==0f)fit();
            long d=player.getDuration(),p=player.getCurrentPosition();
            if(!dragging){clock.setText(time(p));end.setText(time(d));seek.setProgress(d>0?(int)(p*10000/d):0);}
            if(!dragging&&cinema){movieSeek.setProgress(seek.getProgress());elapsed.setText(time(p)+" / "+time(d));}
            handler.postDelayed(this,player.isPlaying()?350:900);
        }
    };
    void toggleLike(int index){
        String key=songs.get(index).mediaId;
        prefs.edit().putBoolean(key,!prefs.getBoolean(key,false)).apply();
        dataVersion++;
        if(opened)rebuild();
        refresh();
    }
    void updateDock(){
        // Follow playback order, independent of library search and filters.
        boolean available=ready&&player!=null&&player.getMediaItemCount()==songs.size();
        boolean looping=available&&player.getRepeatMode()==Player.REPEAT_MODE_ONE;
        int next=available&&!looping?player.getNextMediaItemIndex():C.INDEX_UNSET;
        boolean preview=next>=0&&next<songs.size()&&next!=selected;
        dockNext=!opened&&preview?next:C.INDEX_UNSET;
        boolean showArt=opened||preview;
        mini.setVisibility(showArt?VISIBLE:GONE);
        smallPlay.setVisibility(opened?VISIBLE:GONE);
        dockArrow.set(opened?"Down":"Up");
        dockArrow.setContentDescription(opened?"Close library":"Open library");
        dockLabel.setTextColor(accent);
        if(opened){
            bindArt(mini,selected);
            dockLabel.setText(player!=null&&player.isPlaying()?"NOW PLAYING":"PAUSED");
            dockTitle.setText(name(selected));
            smallPlay.set(player!=null&&player.isPlaying()?"Pause":"Play");
            smallPlay.tint(accent);
        }else if(preview){
            bindArt(mini,next);
            dockLabel.setText("UP NEXT");
            dockTitle.setText(name(next));
        }else{
            dockLabel.setText(looping?"REPEAT ONE":"LIBRARY");
            dockTitle.setText("Swipe up for tracks");
        }
    }
    void drawer(){
        shade=layer(root,new View(this),F,F,CENTER);shade.setBackgroundColor(0xaa000000);
        shade.setVisibility(GONE);shade.setOnClickListener(v->slide(false));
        sheet=layer(root,line(true),F,F,BOTTOM);sheet.setBackground(pill(PANEL,26));sheet.setClickable(true);
        LinearLayout grip=add(sheet,line(true),F,88,0);
        add(grip,new View(this),42,4,0).setBackground(pill(0xff707077,3));
        gap(grip,8);
        handle=add(grip,line(false),F,58,0);gap(handle,18);
        mini=add(handle,art(9),46,46,0);
        ((LinearLayout.LayoutParams)mini.getLayoutParams()).setMarginEnd(dp(12));
        LinearLayout caption=add(handle,line(true),0,F,1);
        dockLabel=add(caption,label("",11,accent),F,19,0);
        dockLabel.setTypeface(bold);dockLabel.setLetterSpacing(.12f);
        dockTitle=add(caption,label("",16,WHITE),F,25,0);dockTitle.setTypeface(bold);
        smallPlay=add(handle,icon("Play",24,accent,this::toggle),44,48,0);
        dockArrow=add(handle,icon("Up",22,WHITE,null),44,48,0);gap(handle,10);
        grip.setOnClickListener(v->{
            if(opened||dockNext==C.INDEX_UNSET){slide(!opened);return;}
            if(player==null||!ready||player.getNextMediaItemIndex()!=dockNext)return;
            player.seekTo(dockNext,0);
            player.prepare();
            player.play();
        });
        dockArrow.setOnClickListener(v->slide(!opened));
        int slop=ViewConfiguration.get(this).getScaledTouchSlop();
        View.OnTouchListener dockGesture=(v,e)->{
            float y=e.getRawY();
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    start=y;startX=e.getRawX();origin=sheet.getTranslationY();
                    pressedNext=dockNext;dockDragged=false;dockCancelled=false;break;
                case MotionEvent.ACTION_POINTER_DOWN:
                    dockCancelled=true;break;
                case MotionEvent.ACTION_MOVE:
                    if(Math.abs(e.getRawX()-startX)>slop)dockCancelled=true;
                    if(!dockDragged&&Math.abs(y-start)<=slop)break;
                    if(!dockDragged){
                        sheet.animate().cancel();
                        if(!opened&&y<start)showPlayingTrack();
                    }
                    dockDragged=true;
                    sheet.setTranslationY(Math.max(dp(42),Math.min(root.getHeight()-dp(88),origin+y-start)));
                    shade.setVisibility(VISIBLE);
                    shade.setAlpha(Math.max(0,Math.min(1,1-sheet.getTranslationY()/root.getHeight())));break;
                case MotionEvent.ACTION_UP:
                    if(dockDragged||Math.abs(y-start)>slop){
                        slide(Math.abs(y-start)<=slop?opened:y<start);
                    }else if(!dockCancelled&&Math.abs(e.getRawX()-startX)<=slop){
                        if(v==grip&&e.getY()<handle.getTop())slide(!opened);
                        else if(v==dockArrow||pressedNext==dockNext)v.performClick();
                    }
                    break;
                case MotionEvent.ACTION_CANCEL:slide(opened);break;
            }
            return true;
        };
        grip.setOnTouchListener(dockGesture);
        dockArrow.setOnTouchListener(dockGesture);
        smallPlay.setOnTouchListener(dockGesture);
        LinearLayout header=add(sheet,line(false),F,50,0);
        gap(header,16);
        libraryStatus=add(header,label("Library",18,WHITE),0,F,1);
        libraryStatus.setTypeface(bold);
        
        LinearLayout tools=add(sheet,line(false),F,50,0);
        gap(tools,12);
        String[] categories={"All","Audio","Video","Liked"};
        for(int k=0;k<4;k++){
            final int f=k;
            filters[k]=add(tools,chip(categories[k],()->{filter=f;applyLibraryFilter();}),0,36,1);
            gap(tools,6);
        }
        gap(tools,6);
        LinearLayout field=add(sheet,line(false),F,50,0);gap(field,14);
        search=add(field,new EditText(this),0,40,1);gap(field,14);
        search.setHint("Search songs or artists");search.setSingleLine();
        search.setTextSize(14);search.setBackground(pill(BG,12));search.setPadding(dp(14),0,dp(14),0);
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(android.text.Editable e){
                applyLibraryFilter();
                String query=e.toString().trim();
                handler.removeCallbacks(delayedOnlineSearch);
                onlineResults.clear();onlineQuery=query;
                rebuild();
                if(!query.isEmpty())handler.postDelayed(delayedOnlineSearch,450);
            }
        });
        list=add(sheet,new TrackList(this),F,0,1);list.setDivider(null);
        list.setOnScrollListener(new AbsListView.OnScrollListener(){
            public void onScrollStateChanged(AbsListView v,int state){
                if(state==SCROLL_STATE_TOUCH_SCROLL)followPlayback=false;
            }
            public void onScroll(AbsListView v,int first,int visible,int total){}
        });
        list.setPadding(0,0,0,dp(64));list.setClipToPadding(false);
        list.setAdapter(new BaseAdapter(){
            public int getCount(){return shown.size();}
            public Object getItem(int i){return rowItem(shown.get(i));}
            public long getItemId(int i){return i;}
            public View getView(int position,View old,ViewGroup group){
                int rowIndex=shown.get(position);boolean online=rowIndex<0;
                int i=online?-rowIndex-1:rowIndex;
                MediaItem item=rowItem(rowIndex);
                boolean active=!online&&i==selected;
                LinearLayout row=line(false);
                row.setLayoutParams(new AbsListView.LayoutParams(F,dp(70)));
                if(active)row.setBackgroundColor(0x17ffffff);
                gap(row,18);
                if(active){
                    boolean playing=player!=null&&player.isPlaying();
                    Icon status=add(row,icon(playing?"Wave":"Play",23,accent,Main.this::toggle),48,48,0);
                    status.setFocusable(false);
                    status.setContentDescription(playing?"Pause":"Play");
                    status.setBackground(pill(SOFT,10));
                }else bindArt(add(row,art(10),48,48,0),item);
                gap(row,14);
                LinearLayout names=add(row,line(true),0,F,1);
                add(names,label(item.mediaMetadata.title.toString(),16,active?accent:WHITE),F,26,0).setTypeface(bold);
                add(names,label((online?"♪  ":item.mediaMetadata.mediaType==MediaMetadata.MEDIA_TYPE_VIDEO?"▶  ":"")+item.mediaMetadata.artist.toString(),13,MUTED),F,20,0);
                if(!online&&prefs.getBoolean(item.mediaId,false)){
                    Icon heart=add(row,icon("Liked",20,accent,()->toggleLike(i)),52,F,0);
                    heart.setFocusable(false);
                    heart.setContentDescription("Unlike "+item.mediaMetadata.title);
                }else if(!active)add(row,icon("Play",20,online?ORANGE:MUTED,null),52,F,0);
                return row;
            }
        });
        list.setOnItemClickListener((parent,row,position,id)->{
            if(player==null||!ready)return;
            int rowIndex=shown.get(position);
            if(rowIndex<0){playOnline(onlineResults.get(-rowIndex-1));return;}
            int i=rowIndex;
            if(i==selected){
                if(!player.isPlaying())toggle();
                slide(false);
                return;
            }
            int[] xy=new int[2];((LinearLayout)row).getChildAt(1).getLocationInWindow(xy);
            int[] base=new int[2];root.getLocationInWindow(base);
            ImageView fly=layer(root,art(10),48,48,TOP|START);
            bindArt(fly,i);fly.setX(xy[0]-base[0]);fly.setY(xy[1]-base[1]);
            player.seekTo(i,0);player.prepare();player.play();slide(false);
            fly.setRotation(-12);fly.animate().x(dp(18)).y(root.getHeight()-dp(62)).rotation(0)
                .setDuration(420).setInterpolator(new android.view.animation.OvershootInterpolator(.72f))
                .withEndAction(()->fly.animate().alpha(0).setDuration(130)
                    .withEndAction(()->root.removeView(fly)).start()).start();
        });
    }
    void searchOnline(String query){
        if(query.isEmpty())return;
        onlineWorker.execute(()->{
            try{
                ArrayList<OnlineMusic.Song> found=OnlineMusic.search(this,query);
                handler.post(()->{
                    if(search==null||isDestroyed()||!query.equals(search.getText().toString().trim()))return;
                    onlineResults.clear();onlineResults.addAll(found);rebuild();
                    if(found.isEmpty())libraryStatus.setText("No online matches · "+shown.size()+" local");
                });
            }catch(Throwable error){handler.post(()->{
                if(search!=null&&!isDestroyed()&&query.equals(search.getText().toString().trim()))
                    libraryStatus.setText("Online search unavailable");
            });}
        });
    }
    private int ensureOnlineSong(OnlineMusic.Song result){
        String id="ripple://yt/"+result.id;
        for(int i=0;i<songs.size();i++)if(songs.get(i).mediaId.equals(id))return i;
        MediaItem item=new MediaItem.Builder().setMediaId(id)
            .setUri(id).setMediaMetadata(new MediaMetadata.Builder()
            .setTitle(result.title).setArtist(result.artist)
            .setAlbumTitle(result.album.isEmpty()?"YouTube Music":result.album)
            .setArtworkUri(result.image.isEmpty()?null:Uri.parse(result.image))
            .setIsPlayable(true).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC).build()).build();
        baseItems.add(item);songs.add(item);dataVersion++;
        if(player!=null)player.addMediaItem(item);
        return songs.size()-1;
    }
    void fitStageCover(){
        if(stageCover==null||stage==null)return;
        int w=stage.getWidth(),h=stage.getHeight();
        if(w<=0||h<=0)return;
        int side=Math.max(dp(160),Math.min(Math.min(w-dp(44),h-dp(116)),dp(340)));
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)stageCover.getLayoutParams();
        if(lp.width!=side||lp.height!=side){
            lp.width=side;lp.height=side;lp.gravity=CENTER;
            stageCover.setLayoutParams(lp);
        }
    }
    void updateStagePager(){
        if(stageDotPhoto==null)return;
        stageDotPhoto.setBackground(pill(!stageShowVisualizer?accent:0x55ffffff,3));
        stageDotVis.setBackground(pill(stageShowVisualizer?accent:0x55ffffff,3));
        stageDotPhoto.getLayoutParams().width=dp(!stageShowVisualizer?14:6);
        stageDotVis.getLayoutParams().width=dp(stageShowVisualizer?14:6);
        stageDotPhoto.requestLayout();
        stageDotVis.requestLayout();
        stageLblPhoto.setTextColor(!stageShowVisualizer?accent:MUTED);
        stageLblVis.setTextColor(stageShowVisualizer?accent:MUTED);
    }
    void setStageMode(boolean showVis,boolean animate){
        if(movie()){showVis=false;animate=false;}
        boolean changed=stageShowVisualizer!=showVis;
        stageShowVisualizer=showVis;
        updateStagePager();
        if(stageCover==null)return;
        stageCover.animate().cancel();
        float dist=Math.max(dp(140),stage!=null?stage.getWidth()*0.48f:dp(200));
        if(!animate){
            stageCover.setTranslationX(0f);
            stageCover.setAlpha(1f);
            stageCover.setVisibility(!movie()&&!showVis?VISIBLE:GONE);
            syncVisuals();
            return;
        }
        if(showVis){
            if(changed){
                syncVisuals();
                stageCover.setVisibility(VISIBLE);
                stageCover.animate().translationX(-dist).alpha(0f).setDuration(220)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .withEndAction(()->{if(stageShowVisualizer){stageCover.setVisibility(GONE);stageCover.setTranslationX(0f);stageCover.setAlpha(1f);}}).start();
            }else syncVisuals();
        }else{
            bindArt(stageCover,selected);
            stageCover.setVisibility(VISIBLE);
            if(changed&&stageCover.getTranslationX()==0f){
                stageCover.setTranslationX(-dist);
                stageCover.setAlpha(0.15f);
            }
            stageCover.animate().translationX(0f).alpha(1f).setDuration(220)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .withEndAction(this::syncVisuals).start();
        }
    }
    void setupStageSwipe(){
        int slop=ViewConfiguration.get(this).getScaledTouchSlop();
        stage.setOnTouchListener((v,e)->{
            if(movie()||isInPictureInPictureMode())return false;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    stageDragStartX=e.getRawX();
                    stageDragStartY=e.getRawY();
                    stageDragging=false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx=e.getRawX()-stageDragStartX;
                    float dy=e.getRawY()-stageDragStartY;
                    if(!stageDragging){
                        if(Math.abs(dx)<=slop||Math.abs(dx)<Math.abs(dy)*1.1f)return false;
                        stageDragging=true;
                        stageCover.animate().cancel();
                        stageCover.setVisibility(VISIBLE);
                        if(!stageShowVisualizer&&dx<0){
                            // Reveal visualizer underneath while dragging left
                            stageShowVisualizer=true;syncVisuals();stageShowVisualizer=false;
                        }
                    }
                    float width=Math.max(1f,stage.getWidth());
                    float tx=stageShowVisualizer?Math.min(0f,-width*0.48f+dx):Math.min(dp(28),dx);
                    stageCover.setTranslationX(tx);
                    stageCover.setAlpha(Math.max(0f,Math.min(1f,1f-Math.abs(tx)/(width*0.55f))));
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if(!stageDragging)return false;
                    float totalDx=e.getRawX()-stageDragStartX;
                    float threshold=Math.max(dp(48),stage.getWidth()*0.16f);
                    stageDragging=false;
                    if(!stageShowVisualizer&&totalDx<-threshold){
                        setStageMode(true,true);
                    }else if(stageShowVisualizer&&totalDx>threshold){
                        setStageMode(false,true);
                    }else{
                        setStageMode(stageShowVisualizer,true);
                    }
                    return true;
            }
            return false;
        });
    }
    void playOnline(OnlineMusic.Song result){
        if(player==null){toast("Player is starting");return;}
        toast("Connecting to YouTube Music…");
        int idx=ensureOnlineSong(result);
        selected=idx;
        stageShowVisualizer=false;
        recordRecent(songs.get(idx).mediaId);
        player.seekToDefaultPosition(selected);player.prepare();player.play();
        if(opened)slide(false);
        showPlayerScreen();
        refresh();
    }
    void playOnlineAlbum(ArrayList<OnlineMusic.Song> tracks,int startIndex,boolean shuffle){
        if(player==null){toast("Player is starting");return;}
        if(tracks==null||tracks.isEmpty())return;
        toast("Connecting to YouTube Music…");
        int target=-1;
        for(int i=0;i<tracks.size();i++){
            int idx=ensureOnlineSong(tracks.get(i));
            if(i==startIndex)target=idx;
        }
        if(target<0)return;
        selected=target;
        stageShowVisualizer=false;
        recordRecent(songs.get(target).mediaId);
        player.setShuffleModeEnabled(shuffle);
        player.seekToDefaultPosition(selected);player.prepare();player.play();
        if(opened)slide(false);
        showPlayerScreen();
        refresh();
    }
    int target(){return opened?dp(42):root.getHeight()-dp(88);}
    void position(){sheet.setTranslationY(target());}
    void slide(boolean open){
        list.cancelDrag();
        if(open&&!opened)showPlayingTrack();
        if(!open)followPlayback=false;
        opened=open;
        sheet.setVisibility(open||!homeVisible?VISIBLE:GONE);
        syncVisuals();
        if(!open){
            search.clearFocus();
            getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(),0);
        }
        updateDock();
        shade.setVisibility(open?VISIBLE:GONE);shade.setAlpha(1);
        sheet.animate().translationY(target()).setDuration(275).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }
    @Override public void onPictureInPictureModeChanged(boolean active,Configuration cfg){
        super.onPictureInPictureModeChanged(active,cfg);layout();
    }
    FrameLayout visualSheet;
    void dismissVisuals(){
        if(visualSheet!=null){
            root.removeView(visualSheet);
            visualSheet=null;
            syncVisuals();
        }
    }
    void chooseVisual(){
        if(movie()||visualSheet!=null)return;
        visualSheet=layer(root,new FrameLayout(this),F,F,CENTER);
        syncVisuals();
        visualSheet.setBackgroundColor(0xb8000000);
        visualSheet.setOnClickListener(v->dismissVisuals());
        ScrollView scroll=layer(visualSheet,new ScrollView(this),F,W,BOTTOM);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout panel=line(true);
        scroll.addView(panel);panel.setClickable(true);
        panel.setBackground(pill(PANEL,26));
        panel.setPadding(dp(15),dp(10),dp(15),dp(16));
        add(panel,new View(this),40,4,0).setBackground(pill(0xff676770,3));
        LinearLayout header=add(panel,line(false),F,64,0);
        gap(header,4);
        add(header,label("VISUALIZERS",32,WHITE),0,F,1).setTypeface(title);
        add(header,icon("Close",22,WHITE,this::dismissVisuals),40,40,0).setBackground(pill(SOFT,24));
        Space sample=new Space(this);
        sample.color(accent);
        int height=Math.max(95,Math.min(152,(root.getHeight()-dp(190))/4*100/dp(100)));
        LinearLayout row=null;
        for(int i=0;i<Space.NAMES.length;i++){
            if(i%2==0){
                row=add(panel,line(false),F,height,0);
            }else gap(row,10);
            final int index=i;
            boolean current=space.mode==i;
            FrameLayout tile=add(row,new FrameLayout(this),0,F,1);
            tile.setClickable(true);tile.setSelected(current);
            tile.setContentDescription(Space.NAMES[i]+(current?", selected":""));
            tile.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            ImageView thumb=layer(tile,new ImageView(this),F,F,CENTER);
            thumb.setBackground(pill(0xff0d0d11,16));
            thumb.setClipToOutline(true);
            thumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
            thumb.setImageBitmap(sample.preview(index,300));
            ((FrameLayout.LayoutParams)thumb.getLayoutParams()).bottomMargin=dp(23);
            LinearLayout caption=layer(tile,line(false),F,33,BOTTOM);
            caption.setBackground(pill(0xff0d0d11,12));
            gap(caption,12);
            TextView name=add(caption,label(Space.NAMES[i],14,current?accent:WHITE),0,F,1);
            name.setTypeface(bold);
            if(current){
                TextView tick=add(caption,label("✓",14,BG),20,20,0);
                tick.setGravity(CENTER);tick.setBackground(pill(accent,20));gap(caption,10);
            }
            android.graphics.drawable.GradientDrawable border=pill(Color.TRANSPARENT,15);
            border.setStroke(dp(current?2:1),current?accent:0xff333339);
            tile.setForeground(border);
            tile.setOnClickListener(v->{
                space.mode=index;space.invalidate();
                prefs.edit().putInt("mode",index).apply();
                dismissVisuals();
                setStageMode(true,true);
                layout();
                space.setAlpha(.38f);space.animate().alpha(1f).setDuration(180).start();
            });
            if(i%2==1&&i<Space.NAMES.length-1)gap(panel,9);
        }
        scroll.setTranslationY(dp(100));scroll.setAlpha(.15f);
        scroll.animate().translationY(0).alpha(1).setDuration(190).start();
    }
    @Override public void onBackPressed(){
        if(youtubeOverlay!=null){closeYouTubeVideo(true);return;}
        if(list.cancelDrag())return;
        if(visualSheet!=null){dismissVisuals();return;}
        if(mixer!=null){closeMixer();return;}
        if(opened){slide(false);return;}
        if(cinema||full){toggleScreen();return;}
        popScreen();
    }
    @Override protected void onStop(){
        library.stop();
        if(player!=null&&ready)prefs.edit().putString("current",songs.get(selected).mediaId).putInt("selected",selected).putLong("pos",player.getCurrentPosition()).apply();
        super.onStop();
    }
    @Override protected void onDestroy(){
        if(youtubeWebView!=null){youtubeWebView.destroy();youtubeWebView=null;}
        if(browser!=null)browser.cleanup();
        library.close();pictures.close();onlineWorker.shutdownNow();handler.removeCallbacksAndMessages(null);
        if(player!=null)player.clearVideoTextureView(video);
        MediaController.releaseFuture(connection);super.onDestroy();
    }
}




