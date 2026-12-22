package in.hippo.player;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.*;
import static android.view.Gravity.*;
import static android.view.View.*;
import static java.lang.Math.*;

abstract class Mixer extends Ui {
    SharedPreferences prefs;
    FrameLayout root;
    View mixer;
    boolean reacting,enabled;
    String active;
    int[] values;
    int focus=-1;
    private Spectrum spectrum;
    private Faders faders;
    private Bass bass;
    private Power power;
    private HorizontalScrollView carousel;
    private LinearLayout choices;
    private TextView songName,songArtist,save,reading;
    private ImageView artwork;
    private Icon monitor,brand;
    private static final String[] names={"Hip-hop","Electronic","808","Club","Vocals","Night","Air","Flat","My mix"};
    private static final int[][] curves={
        {5,5,3,0,-2,0,2,1,3,2,3},{5,3,1,-2,-1,1,0,3,5,4,2},
        {7,6,2,-2,-3,0,2,1,2,1,4},{4,5,1,-2,-2,1,2,4,3,2,2},
        {-3,-2,0,1,3,4,3,2,0,-1,0},{-5,-3,-1,0,2,2,1,-1,-3,-5,0},
        {-2,-1,0,0,0,1,2,3,5,6,0},new int[11]
    };

    abstract String mixerName();
    abstract String mixerArtist();
    abstract void mixerArt(ImageView target);
    abstract void toggle();
    abstract void mixerNext();

    private int color(){return enabled?accent:0xff93939f;}
    private int tint(int alpha){return (color()&0xffffff)|(alpha<<24);}
    String signed(int v){return (v>0?"+":"")+v;}
    String hz(int i){return i<5?""+Engine.HZ[i]:Engine.HZ[i]/1000+"k";}
    void updateMixer(){
        if(mixer==null)return;
        songName.setText(mixerName());songArtist.setText(mixerArtist());mixerArt(artwork);
        monitor.set(reacting?"Pause":"Play");monitor.setBackground(pill(accent,30));
        brand.tint(accent);
        paintControls();
    }
    private void paintControls(){
        spectrum.invalidate();faders.invalidate();bass.invalidate();power.invalidate();
        for(int i=0;i<choices.getChildCount();i++)choices.getChildAt(i).invalidate();
        reading.setText(focus>=0?hz(focus)+" Hz   "+signed(values[focus])+" dB":active);
        reading.setTextColor(color());
        save.setTextColor(active.equals("My mix")?accent:WHITE);
    }
    private void apply(){
        Playback.gain=enabled?values.clone():new int[11];
        SharedPreferences.Editor ed=prefs.edit().putBoolean("enabled",enabled).putString("preset",active);
        for(int i=0;i<11;i++)ed.putInt("g"+i,values[i]);
        ed.apply();paintControls();
    }
    private void saveMix(){
        SharedPreferences.Editor ed=prefs.edit();
        for(int i=0;i<11;i++)ed.putInt("custom"+i,values[i]);
        ed.putBoolean("hasMix",true).apply();
        active="My mix";apply();revealPreset();
        Toast.makeText(this,"Saved to My mix",Toast.LENGTH_SHORT).show();
    }
    private void use(int index){
        if(index==curves.length){
            if(!prefs.getBoolean("hasMix",false)){
                Toast.makeText(this,"Tap Save mix to store your settings",Toast.LENGTH_SHORT).show();return;
            }
            for(int i=0;i<11;i++)values[i]=prefs.getInt("custom"+i,0);
        }else values=curves[index].clone();
        active=names[index];enabled=true;apply();revealPreset();
    }
    private void revealPreset(){
        int i=Arrays.asList(names).indexOf(active);
        if(i>=0){
            View item=choices.getChildAt(i);
            carousel.smoothScrollTo(max(0,item.getLeft()-dp(20)),0);
        }
    }
    void closeMixer(){
        if(mixer==null)return;
        root.removeView(mixer);mixer=null;spectrum=null;focus=-1;
    }
    void showMixer(){
        if(mixer!=null)return;
        enabled=prefs.getBoolean("enabled",true);values=Playback.settings(prefs);
        active=prefs.getString("preset","Custom");
        if(active.equals("Custom")){
            for(int i=0;i<curves.length;i++)if(Arrays.equals(values,curves[i]))active=names[i];
        }
        LinearLayout full=layer(root,line(true),F,F,CENTER);
        mixer=full;full.setClickable(true);full.setBackgroundColor(BG);
        LinearLayout top=add(full,line(false),F,60,0);
        gap(top,16);brand=add(top,icon("Hippo",42,accent,null),44,F,0);
        flex(top);power=add(top,new Power(),78,46,0);gap(top,10);
        add(top,icon("Close",23,WHITE,this::closeMixer),44,44,0).setBackground(pill(PANEL,24));gap(top,16);

        ScrollView scroll=add(full,new ScrollView(this),F,0,1);
        scroll.setVerticalScrollBarEnabled(false);scroll.setFillViewport(true);
        LinearLayout panel=line(true);scroll.addView(panel);
        LinearLayout head=add(panel,line(false),F,68,0);
        gap(head,18);TextView heading=add(head,label("EQUALIZER",46,WHITE),0,F,1);
        heading.setTypeface(title);heading.setLetterSpacing(-.016f);
        save=add(head,chip("Save mix",this::saveMix),W,38,0);
        GradientDrawable frame=pill(0xff161619,25);frame.setStroke(dp(1),0xff36363c);
        save.setBackground(frame);gap(head,18);
        gap(panel,6);
        carousel=add(panel,new HorizontalScrollView(this),F,46,0);
        carousel.setHorizontalScrollBarEnabled(false);carousel.setClipToPadding(false);
        carousel.setPadding(dp(16),0,dp(12),0);
        choices=line(false);carousel.addView(choices);
        for(int i=0;i<names.length;i++){
            Preset option=new Preset(i);
            add(choices,option,option.width,44,0);
        }
        gap(panel,8);
        spectrum=add(panel,new Spectrum(),F,164,1.05f);
        LinearLayout bar=add(panel,line(false),F,38,0);gap(bar,20);
        TextView bands=add(bar,label("10 BANDS    /    ±12 dB",11,MUTED),0,F,1);
        bands.setLetterSpacing(.10f);bands.setTypeface(bold);
        reading=add(bar,label("",14,accent),W,F,0);reading.setTypeface(bold);gap(bar,20);
        faders=add(panel,new Faders(),F,174,1);
        gap(panel,16);
        LinearLayout bassRow=add(panel,line(false),F,84,0);
        gap(bassRow,16);bass=add(bassRow,new Bass(),0,F,1);gap(bassRow,16);
        gap(panel,16);

        LinearLayout dock=add(full,line(false),F,82,0);
        dock.setBackground(pill(0xff19191e,22));gap(dock,17);
        artwork=add(dock,art(10),50,50,0);gap(dock,12);
        LinearLayout text=add(dock,line(true),0,F,1);
        songName=add(text,label("",16,WHITE),F,24,0);songName.setTypeface(bold);
        songArtist=add(text,label("",13,MUTED),F,20,0);
        bind(text,this::closeMixer);bind(artwork,this::closeMixer);
        monitor=add(dock,icon("Play",22,BG,this::toggle),44,44,0);
        gap(dock,4);add(dock,icon("Next",22,WHITE,this::mixerNext),48,48,0);gap(dock,8);
        updateMixer();
        carousel.post(()->{if(mixer==full)revealPreset();});
        full.setAlpha(.1f);full.setTranslationY(dp(65));
        full.animate().alpha(1).translationY(0).setDuration(235).start();
    }

    // Canvas coordinates below are in density-independent pixels.
    abstract class Surface extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final float scale=getResources().getDisplayMetrics().density;
        float w,h;
        Surface(){super(Mixer.this);}
        @Override protected void onDraw(Canvas c){
            w=getWidth()/scale;h=getHeight()/scale;
            c.scale(scale,scale);
            p.setStyle(Paint.Style.FILL);p.setStrokeCap(Paint.Cap.ROUND);p.setShader(null);
            drawSurface(c);
        }
        abstract void drawSurface(Canvas c);
        void text(Canvas c,String s,float x,float y,float size,int col,Typeface type,Paint.Align align){
            p.setColor(col);p.setTextSize(size);p.setTypeface(type);p.setTextAlign(align);
            p.setStyle(Paint.Style.FILL);c.drawText(s,x,y,p);
        }
        void line(Canvas c,float x,float y,float x1,float y1,float thick,int col){
            p.setColor(col);p.setStrokeWidth(thick);c.drawLine(x,y,x1,y1,p);
        }
        void rect(Canvas c,float l,float t,float r,float b,float radius,int col){
            p.setStyle(Paint.Style.FILL);p.setColor(col);c.drawRoundRect(l,t,r,b,radius,radius,p);
        }
        void dot(Canvas c,float x,float y,float r,int col){
            p.setStyle(Paint.Style.FILL);p.setColor(col);c.drawCircle(x,y,r,p);
        }
    }
    final class Power extends Surface{
        Power(){bind(this,()->{enabled=!enabled;apply();});}
        @Override void drawSurface(Canvas c){
            setContentDescription(enabled?"Turn equalizer off":"Turn equalizer on");
            rect(c,1,7,w-1,h-7,20,enabled?tint(42):SOFT);
            dot(c,enabled?w-18:18,h/2,11,color());
            text(c,enabled?"ON":"OFF",enabled?24:w-26,h/2+4,12,enabled?accent:WHITE,bold,Paint.Align.CENTER);
        }
    }
    final class Preset extends Surface{
        final int index,width;
        Preset(int i){
            index=i;setContentDescription(names[i]);
            p.setTextSize(14);p.setTypeface(bold);
            width=(int)ceil(p.measureText(names[i]))+61;
            bind(this,()->use(index));
        }
        @Override void drawSurface(Canvas c){
            boolean chosen=active.equals(names[index]);
            int col=chosen?BG:WHITE;
            rect(c,0,2,w-8,h-2,12,chosen?color():PANEL);
            int symbol=chosen?BG:color();
            int[] shape=index<curves.length?curves[index]:values;
            for(int i=0;i<5;i++){
                float half=2.1f+abs(shape[2*i])*.76f;
                line(c,12+i*3.4f,h/2-half,12+i*3.4f,h/2+half,2,symbol);
            }
            text(c,names[index],35,h/2+5,14,col,bold,Paint.Align.LEFT);
        }
    }

    abstract class Editor extends Surface {
        float low,high;
        int locked;
        float spacing(){return (w-30)/10;}
        float at(int i){return 15+(i+.5f)*spacing();}
        float y(int i){return (high+low)*.5f-values[i]*(low-high)/24;}
        @Override public boolean onTouchEvent(MotionEvent e){
            int band=max(0,min(9,(int)((e.getX()/scale-15)/spacing())));
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
                locked=band;getParent().requestDisallowInterceptTouchEvent(true);
            }
            if(this instanceof Faders)band=locked;
            if(e.getActionMasked()!=MotionEvent.ACTION_CANCEL){
                focus=band;
                int gain=min(12,max(-12,round(12-24*(e.getY()/scale-high)/(low-high))));
                if(gain!=values[band]||!enabled){
                    if(gain==0)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    values[band]=gain;active="Custom";enabled=true;apply();
                }
            }
            if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)focus=-1;
            paintControls();return true;
        }
    }
    final class Spectrum extends Editor{
        final float[] energy=new float[10],bins=new float[10];
        final Path wave=new Path();
        final float[] heights=new float[121];
        final float[] stars=new float[540];
        int oldColor;
        float oldHeight,oldWidth;
        Shader halo,ink;
        Spectrum(){
            setContentDescription("Drag the frequency curve");
            Random random=new Random(216);
            for(int i=0;i<stars.length;i++)stars[i]=random.nextFloat();
        }
        @Override void drawSurface(Canvas c){
            high=18;low=h-18;
            Engine source=Playback.analyser;
            if(reacting&&source!=null)source.read(bins);else Arrays.fill(bins,0);
            for(int i=0;i<10;i++)energy[i]+=(bins[i]-energy[i])*(bins[i]>energy[i]?.65f:.19f);
            float t=reacting?(SystemClock.uptimeMillis()%60000)*.0010472f:.8f;
            if(color()!=oldColor||oldHeight!=h||oldWidth!=w){
                oldColor=color();oldHeight=h;oldWidth=w;
                halo=new RadialGradient(0,0,1,tint(67),tint(0),Shader.TileMode.CLAMP);
                ink=new LinearGradient(0,0,w,h,new int[]{tint(90),color(),tint(165),color(),tint(110)},null,Shader.TileMode.CLAMP);
            }
            c.save();c.translate(w*.45f,h*.52f);c.scale(w*.64f,h*.5f);
            p.setShader(halo);p.setAlpha(255);c.drawCircle(0,0,1,p);p.setShader(null);c.restore();
            for(int i=0;i<stars.length;i+=3){
                float strength=stars[i+2];
                dot(c,stars[i]*w,(.07f+stars[i+1]*.86f)*h,.28f+strength*.63f,tint((int)(strength*135)));
            }
            for(int i=0;i<10;i++){
                line(c,at(i),high,at(i),low,.7f,0x12ffffff);
            }
            line(c,14,h/2,w-14,h/2,.8f,0x28ffffff);
            for(int j=0;j<121;j++){
                float u=9*j/120f;int k=min(8,(int)u);
                float m=u-k;m=m*m*(3-2*m);
                heights[j]=y(k)+(y(k+1)-y(k))*m;
            }
            // Each contour follows the EQ, with the spectrum lifting its front and back edges.
            p.setShader(ink);p.setStyle(Paint.Style.STROKE);
            for(int row=0;row<47;row++){
                float z=row/46f;
                wave.reset();
                for(int j=0;j<=120;j++){
                    float u=j/120f,k=u*9;int i=min(8,(int)k);
                    float sound=energy[i]+(energy[i+1]-energy[i])*(k-i);
                    float phase=(float)(u*12+t*2+z*4);
                    double ripple=sin(phase)+.5*sin(18*u-z*3-t)+.33*cos(29*u+z*6-t*3);
                    float amp=(float)(.105+.15*sound+.035*cos(u*9+t));
                    float py=heights[j]*.56f+h*.22f+h*((z-.5f)*.28f+amp*(float)ripple);
                    float px=u*(w+26)-13;
                    if(j==0)wave.moveTo(px,py);else wave.lineTo(px,py);
                }
                p.setAlpha((int)(45+78*sin(z*PI)));p.setStrokeWidth(row%7==0?1.05f:.58f);
                c.drawPath(wave,p);
            }
            p.setShader(null);wave.reset();wave.moveTo(at(0),y(0));
            for(int i=1;i<10;i++){
                float mid=(at(i-1)+at(i))/2;
                wave.cubicTo(mid,y(i-1),mid,y(i),at(i),y(i));
            }
            p.setColor(tint(56));p.setStrokeWidth(8);c.drawPath(wave,p);
            p.setColor(color());p.setStrokeWidth(3.2f);c.drawPath(wave,p);
            p.setColor(0xddffffff);p.setStrokeWidth(1.05f);c.drawPath(wave,p);
            for(int i=0;i<10;i++){
                float x=at(i),v=y(i);
                dot(c,x,v,focus==i?15:9,tint(80));
                dot(c,x,v,focus==i?9:6.1f,WHITE);dot(c,x,v,focus==i?6:4.3f,BG);
                dot(c,x,v,focus==i?4:2.6f,color());
            }
            if(reacting)postInvalidateDelayed(33);
        }
    }
    final class Faders extends Editor{
        Faders(){setContentDescription("Ten frequency gains, minus twelve to plus twelve dB");}
        @Override void drawSurface(Canvas c){
            high=32;low=h-33;float center=(high+low)/2;
            for(int i=0;i<10;i++){
                float x=at(i),v=y(i);
                boolean hot=focus==i;
                float size=min(12,spacing()*.40f);
                text(c,signed(values[i]),x,13,size,hot?WHITE:values[i]==0?MUTED:color(),bold,Paint.Align.CENTER);
                text(c,hz(i),x,h-3,size,hot?color():WHITE,body,Paint.Align.CENTER);
                rect(c,x-9,high-7,x+9,low+7,8,hot?tint(40):0xff19191e);
                for(int step=-12;step<=12;step++){
                    float yy=center-step*(low-high)/24;
                    boolean lit=step>=min(0,values[i])&&step<=max(0,values[i]);
                    float width=step%6==0?6:4;
                    line(c,x-width,yy,x+width,yy,2,lit?color():0xff35353d);
                }
                if(i<9)dot(c,x+spacing()/2,center,1.1f,0xff6d6c77);
                rect(c,x-13,v-7,x+13,v+7,4,BG);
                rect(c,x-12,v-6,x+12,v+6,4,hot?WHITE:color());
                line(c,x-6,v,x+6,v,1.6f,BG);
            }
        }
    }
    final class Bass extends Surface{
        Bass(){setContentDescription("Bass Boost, drag left or right, zero to nine dB");}
        @Override void drawSurface(Canvas c){
            rect(c,0,0,w,h,19,PANEL);
            int gain=values[10];
            text(c,"BASS BOOST",18,35,23,WHITE,title,Paint.Align.LEFT);
            text(c,"+"+gain+" dB",19,60,16,color(),bold,Paint.Align.LEFT);
            float left=132,right=w-19,delta=(right-left)/28;
            for(int i=0;i<28;i++){
                float x=left+(i+.5f)*delta;
                float dy=6+20*(i/27f);
                boolean lit=i<round(28*gain/9f);
                rect(c,x-delta*.33f,h/2-dy,x+delta*.33f,h/2+dy,2,lit?color():0xff37373f);
            }
            float marker=left+(right-left)*gain/9f;
            rect(c,marker-2,h/2-29,marker+2,h/2+29,2,WHITE);
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
                if(e.getX()/scale<113)return false;
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            int v=max(0,min(9,round((e.getX()/scale-132)*9/(w-151))));
            if(v!=values[10]&&e.getActionMasked()!=MotionEvent.ACTION_CANCEL){
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                enabled=true;values[10]=v;active="Custom";apply();
            }
            return true;
        }
    }
}
