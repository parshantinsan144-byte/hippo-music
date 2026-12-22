package in.hippo.player;
import android.content.Context;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.util.Log;
import android.view.*;
import java.io.*;
import java.util.Arrays;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
import static android.opengl.GLES30.*;

// A dedicated EGL surface lets SurfaceFlinger present each visualizer frame
// without asking the player UI to rebuild a display list at audio frame rate.
final class GpuSpace extends GLSurfaceView implements GLSurfaceView.Renderer {
    final String[] programs={"field","classic","eclipse","bloom","metro","tunnel","jelly"};
    final int[] program=new int[7],passLoc=new int[7],brushLoc=new int[7],timeLoc=new int[7],
        viewLoc=new int[7],eqLoc=new int[7],angleLoc=new int[7],colorLoc=new int[7];
    final float[] bins=new float[10],levels=new float[10];
    private int width,height,active;
    private float phase,lastX,lastY;
    private long previous;
    private volatile int selected,accent;
    private volatile boolean animate,failed;
    private volatile float yaw,pitch;
    private final Runnable fallback;
    private float requestHz;

    GpuSpace(Context ctx,Runnable fallback){
        super(ctx);this.fallback=fallback;
        setEGLContextClientVersion(3);
        setEGLConfigChooser(8,8,8,0,16,0);
        setPreserveEGLContextOnPause(true);
        setRenderer(this);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
        setContentDescription("Drag to rotate the music visualizer");
    }
    void sync(int mode,int tint,boolean playing,float hz){
        selected=mode;accent=tint;
        boolean run=playing&&getVisibility()==VISIBLE;
        if(run!=animate){
            animate=run;
            setRenderMode(run?RENDERMODE_CONTINUOUSLY:RENDERMODE_WHEN_DIRTY);
        }
        float rate=run?hz:0;
        if(requestHz!=rate){
            requestHz=rate;hint();
        }
        if(!run)requestRender();
    }
    private void hint(){
        if(Build.VERSION.SDK_INT>=30&&getHolder().getSurface().isValid()){
            try{getHolder().getSurface().setFrameRate(requestHz,Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);}
            catch(IllegalArgumentException|IllegalStateException ignored){}
        }
    }
    @Override public void surfaceCreated(SurfaceHolder holder){super.surfaceCreated(holder);hint();}
    @Override public boolean onTouchEvent(MotionEvent event){
        float x=event.getX(),y=event.getY();
        if(event.getActionMasked()==MotionEvent.ACTION_MOVE){
            yaw+=(x-lastX)*.009f;pitch+=(y-lastY)*.009f;
            requestRender();
        }
        lastX=x;lastY=y;return true;
    }
    private String source(String name)throws IOException{
        try(BufferedReader r=new BufferedReader(new InputStreamReader(getContext().getAssets().open("shaders/"+name+".glsl")))){
            StringBuilder text=new StringBuilder();String line;
            while((line=r.readLine())!=null)text.append(line).append('\n');
            return text.toString().replace("\ufeff","");
        }
    }
    private int compile(int type,String source){
        int shader=glCreateShader(type);glShaderSource(shader,source);glCompileShader(shader);
        int[] status=new int[1];glGetShaderiv(shader,GL_COMPILE_STATUS,status,0);
        if(status[0]==0)throw new IllegalStateException(glGetShaderInfoLog(shader));
        return shader;
    }
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        try{
            String common=source("base");
            int frag=compile(GL_FRAGMENT_SHADER,source("paint"));
            for(int i=0;i<program.length;i++){
                int vert=compile(GL_VERTEX_SHADER,common+source(programs[i]));
                int prog=glCreateProgram();program[i]=prog;
                glAttachShader(prog,vert);glAttachShader(prog,frag);glLinkProgram(prog);
                int[] status=new int[1];glGetProgramiv(prog,GL_LINK_STATUS,status,0);
                if(status[0]==0)throw new IllegalStateException(programs[i]+": "+glGetProgramInfoLog(prog));
                glDeleteShader(vert);
                passLoc[i]=glGetUniformLocation(prog,"pass");brushLoc[i]=glGetUniformLocation(prog,"brush");
                timeLoc[i]=glGetUniformLocation(prog,"t");viewLoc[i]=glGetUniformLocation(prog,"viewSize");
                eqLoc[i]=glGetUniformLocation(prog,"levels[0]");angleLoc[i]=glGetUniformLocation(prog,"angles");
                colorLoc[i]=glGetUniformLocation(prog,"accent");
            }
            glDeleteShader(frag);glEnable(GL_BLEND);
            glBlendFuncSeparate(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
            glClearColor(12/255f,12/255f,14/255f,1);
            glDepthFunc(GL_LEQUAL);previous=0;
        }catch(Exception ex){
            failed=true;Log.e("HippoRenderer","Falling back to Canvas",ex);post(fallback);
        }
    }
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){
        width=w;height=h;glViewport(0,0,w,h);
    }
    private void use(int index,int rgb){
        active=index;glUseProgram(program[index]);
        glUniform2f(viewLoc[index],width,height);
        glUniform1f(timeLoc[index],phase);
        glUniform2f(angleLoc[index],yaw,pitch);
        glUniform3f(colorLoc[index],((rgb>>16)&255)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f);
        glUniform1fv(eqLoc[index],10,levels,0);
    }
    private void batch(int pass,int brush,int geometry,int count,int copies){
        glUniform1i(passLoc[active],pass);glUniform1i(brushLoc[active],brush);
        glDrawArraysInstanced(geometry,0,count,copies);
    }
    private void points(int pass,int n,int copies){batch(pass,1,GL_POINTS,n,copies);}
    private void lines(int pass,int n,int copies){batch(pass,0,GL_LINE_STRIP,n,copies);}
    private void halo(int pass){batch(pass,2,GL_TRIANGLE_STRIP,4,1);}
    @Override public void onDrawFrame(GL10 gl){
        if(failed)return;
        long now=System.nanoTime();
        float dt=previous==0?1f/120:Math.min(.05f,(now-previous)*1e-9f);
        previous=now;
        Engine engine=Playback.analyser;
        if(engine!=null&&animate)engine.read(bins);else Arrays.fill(bins,0);
        // Wall-time based attack/release keeps the same audio response on 60/90/120 Hz.
        float attack=1-(float)Math.exp(-dt*65),release=1-(float)Math.exp(-dt*11);
        for(int i=0;i<10;i++)levels[i]+=(bins[i]-levels[i])*(bins[i]>levels[i]?attack:release);
        if(animate)phase+=dt*(.66f+.85f*(levels[0]+levels[1]+levels[2])/3);
        int mode=selected,rgb=mode<3?accent:Scenes.COLORS[mode-3];
        glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        use(0,rgb);halo(0);points(1,240,1);
        use(Math.max(1,mode-1),rgb);
        switch(mode){
            case 0,1,2 -> points(mode,9600,1);
            case 3 -> {
                halo(0);lines(1,121,84);points(2,1500,1);batch(3,4,GL_TRIANGLE_STRIP,4,1);
                lines(4,121,84);points(5,1500,1);batch(6,2,GL_TRIANGLE_STRIP,4,2);
            }
            case 4 -> {
                halo(0);lines(1,53,920);points(2,8,240);halo(3);points(4,210,1);
            }
            case 5 -> {
                halo(0);batch(1,3,GL_TRIANGLE_STRIP,4,1);glEnable(GL_DEPTH_TEST);
                batch(2,5,GL_TRIANGLES,18,121);lines(3,2,121);glDisable(GL_DEPTH_TEST);
            }
            case 6 -> {
                halo(0);batch(4,0,GL_TRIANGLE_STRIP,4,126);batch(1,0,GL_TRIANGLE_STRIP,4,126);
                lines(2,2,600);halo(3);
            }
            case 7 -> {
                halo(0);lines(1,101,69);points(2,21,18);
                lines(3,127,98);points(4,43,33);halo(5);
            }
        }
    }
}
