package in.hippo.player;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import static java.lang.Math.*;

// Parametric surfaces projected through a rotating perspective camera.
final class Space extends View {
    static final String[] NAMES={"Knot","Nova","Terrain","Eclipse","Bloom","Metro","Slipstream","Jelly"};
    private final Scenes scenes=new Scenes();
    private int glowColor;
    int palette(){return mode<3?accent:Scenes.COLORS[mode-3];}
    Bitmap preview(int index,int size){
        mode=index;
        layout(0,0,size,size);
        Bitmap picture=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(picture);
        canvas.drawColor(0xff0d0d11);
        draw(canvas);
        return picture;
    }
    int mode;
    boolean live;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] bins=new float[10],level=new float[10];
    private final float[][] points=new float[18][24000];
    private final int[] sizes=new int[18];
    private final double[] sinU=new double[240],cosU=new double[240];
    private double t=0,spin=.15,tilt=.32;
    private float downX,downY;
    private int accent;
    private long prev;
    private Shader glow;

    Space(Context ctx){
        super(ctx);
        ink.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<240;i++){
            sinU[i]=sin(i*PI/120);cosU[i]=cos(i*PI/120);
        }
        color(0xffff6026);
        setContentDescription("Drag to rotate the music visualizer");
    }
    void color(int c){
        accent=c;
        invalidate();
    }
    private void updateGlow(){
        int accent=palette();
        if(glowColor==accent)return;
        glowColor=accent;
        glow=new RadialGradient(0,0,1,new int[]{(accent&0xffffff)|0x50000000,
            (accent&0xffffff)|0x24000000,accent&0xffffff},null,Shader.TileMode.CLAMP);
    }
    void playing(boolean on){live=on;prev=0;invalidate();}
    @Override public boolean onTouchEvent(MotionEvent e){
        float x=e.getX(),y=e.getY();
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE){
            spin+=(x-downX)*.009;tilt+=(y-downY)*.007;invalidate();
        }
        downX=x;downY=y;
        return true;
    }

    @Override protected void onDraw(Canvas c){

        int w=getWidth(),h=getHeight();
        if(w==0||h==0)return;
        long now=System.nanoTime();
        double dt=prev==0?0:min(.06,(now-prev)/1e9);
        prev=now;
        Engine e=Playback.analyser;
        if(e!=null&&live)e.read(bins);else java.util.Arrays.fill(bins,0);
        for(int i=0;i<10;i++)level[i]+=(bins[i]-level[i])*(bins[i]>level[i]?.68f:.16f);
        double bass=(level[0]+level[1]+level[2])/3,mid=(level[4]+level[5])*.5,air=level[8];
        if(live)t+=dt*(.66+bass*.85);
        updateGlow();
        int accent=palette();
        float unit=min(w,h);
        c.translate(w*.5f,h*.5f);
        c.save();c.scale(unit*.69f,unit*.57f);
        ink.setShader(glow);ink.setAlpha(255);c.drawCircle(0,0,1,ink);ink.setShader(null);c.restore();
        ink.setColor(accent);
        for(int i=0;i<240;i++){
            float r=(float)((i*71%241)/240.+.05);
            ink.setAlpha(40+(i*73)%115);
            c.drawCircle((float)(sinU[i]*w*r*.61),(float)(cosU[i]*h*r*.6),
                unit*(.0009f+.001f*(i%3)+.002f*level[i%10]),ink);
        }
        if(mode>=3){
            scenes.draw(c,mode,unit,t,spin,tilt,level);
            if(live&&isShown())postInvalidateOnAnimation();
            return;
        }
        double uSpin=spin+t*.32,vSpin=tilt+.28*sin(t*.63);
        double ca=cos(uSpin),sa=sin(uSpin),cb=cos(vSpin),sb=sin(vSpin);
        java.util.Arrays.fill(sizes,0);
        for(int i=0;i<240;i++){
            double u=i*PI/120;
            double r=.57+.21*cos(3*u+t*.55);
            double tube=.098+.044*cos(6*u-t*2)+.105*level[i/24];
            double x0=r*cos(2*u),y0=r*sin(2*u),z0=.32*sin(3*u+t*.55);
            for(int j=0;j<40;j++){
                double x,y,z;
                if(mode==0){
                    double v=u*5+j*PI/20+t;
                    double a=tube*cos(v);
                    x=x0+a*cos(2*u);y=y0+a*sin(2*u);z=z0+tube*sin(v);
                }else if(mode==1){
                    double lat=(j-19.5)*PI/40;
                    double rad=.57+.072*sin(7*u+lat*4+t*3)*cos(lat*5-t)
                        +.14*level[j/4]+.04*cos(11*lat+t);
                    x=cosU[i]*cos(lat)*rad;y=sin(lat)*rad;z=sinU[i]*cos(lat)*rad;
                }else{
                    x=(i-120)/95.;z=(j-20)/20.;
                    y=.15*sin(6*x+z*4+t*2)+.07*cos(10*z-t*2)
                        -(.25+.34*level[i/24])*exp(-5*pow(x-.42*sin(z*3+t),2))+.16;
                }
                double xx=x*ca-z*sa,zz=x*sa+z*ca,yy=y*cb-zz*sb;
                double depth=y*sb+zz*cb;
                double scale=unit*(.43+bass*.055)/(1.04-depth*.29);
                int bucket=max(0,min(8,(int)(4+depth*5)));
                if((j+i/6)%10==0)bucket+=9;
                int k=sizes[bucket];
                points[bucket][k]=(float)(xx*scale);
                points[bucket][k+1]=(float)(yy*scale);
                sizes[bucket]=k+2;
            }
        }
        for(int d=0;d<9;d++){
            for(int s=0;s<2;s++){
                int idx=d+s*9;
                ink.setColor(s==1?0xfffff1dd:accent);
                ink.setAlpha(min(255,32+d*24+(int)(mid*45)+s*32));
                ink.setStrokeWidth((float)(unit*(.0017+.00042*d+air*.0016+s*.0007)));
                c.drawPoints(points[idx],0,sizes[idx],ink);
            }
        }
        if(live&&isShown())postInvalidateOnAnimation();
    }
}

