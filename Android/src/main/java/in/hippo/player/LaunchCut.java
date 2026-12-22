package in.hippo.player;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import static java.lang.Math.*;

// Animate the same vector that Android hands off to the player header.
final class LaunchCut extends View {
    private final Ui.Icon mark;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator clock=ValueAnimator.ofFloat(0,1);
    private final int[] target=new int[2], origin=new int[2];
    private final float[] snowX=new float[15],snowY=new float[15],snowSpeed=new float[15],snowRadius=new float[15];
    private float time;

    static void show(FrameLayout content,Ui.Icon mark){
        LaunchCut cut=new LaunchCut(mark);
        content.addView(cut,-1,-1);
        mark.setAlpha(0);
        cut.setClickable(true);
        cut.setOnClickListener(v->cut.clock.end());
        cut.clock.setDuration(1450);
        cut.clock.setInterpolator(new LinearInterpolator());
        cut.clock.addUpdateListener(a->{
            cut.time=a.getAnimatedFraction();
            cut.invalidate();
        });
        cut.clock.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a){
                mark.setAlpha(1);
                if(cut.getParent()==content)content.removeView(cut);
            }
        });
        cut.post(()->{if(cut.isAttachedToWindow())cut.clock.start();});
    }

    private final Path paper=new Path(),star=new Path();
    private final Paint print=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix texture=new Matrix();
    private float width,height;

    private LaunchCut(Ui.Icon mark){
        super(mark.getContext());
        this.mark=mark;
        // A repeating screen-print texture, made once rather than per frame.
        java.util.Random rng=new java.util.Random(26);
        int[] pixels=new int[192*192];
        for(int i=0;i<pixels.length;i++){
            int v=rng.nextInt(256);
            pixels[i]=v<6?0x380f0d0c:v>253?0x65fff2cf:(v%23)<<24;
        }
        print.setShader(new BitmapShader(Bitmap.createBitmap(pixels,192,192,Bitmap.Config.ARGB_8888),
            Shader.TileMode.REPEAT,Shader.TileMode.REPEAT));
        rng.setSeed(83);
        for(int i=0;i<snowX.length;i++){
            snowX[i]=(rng.nextFloat()-.5f)*.62f;
            snowY[i]=rng.nextFloat()*.36f;
            snowSpeed[i]=.5f+rng.nextFloat()*.42f;
            snowRadius[i]=.0014f+rng.nextFloat()*.0018f;
        }
        star.moveTo(0,-1);
        star.quadTo(.05f,-.08f,.86f,0);star.quadTo(.05f,.08f,0,1);
        star.quadTo(-.05f,.08f,-.86f,0);star.quadTo(-.05f,-.08f,0,-1);
        star.close();
    }

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        width=w;height=h;
        float unit=min(width,height);
        texture.setScale(unit/780f,unit/780f);
        print.getShader().setLocalMatrix(texture);
        java.util.Random rng=new java.util.Random(42);
        paper.reset();
        paper.moveTo(-w,-h*3f);
        for(int i=-1;i<=240;i++){
            float x=w*i/240f;
            float rough=(rng.nextFloat()-.5f)*.011f+(float)sin(i*.16)*.004f;
            if(i%31==0)rough+=.015f;
            paper.lineTo(x,-.34f*(x-w*.5f)+rough*unit);
        }
        paper.lineTo(w*2f,-h*3f);paper.close();
    }

    private float ease(float from,float to){
        float t=max(0,min(1,(time-from)/(to-from)));
        return t*t*(3-2*t);
    }

    private void logo(Canvas c,float x,float y,float size,int color,float outline){
        c.save();c.translate(x,y);c.scale(size/24,size/24);c.translate(-12,-12);
        ink.setStyle(outline>0?Paint.Style.STROKE:Paint.Style.FILL);
        ink.setStrokeWidth(outline*24/size);
        ink.setColor(color);
        c.drawPath(mark.path,ink);
        c.restore();
    }

    private void glint(Canvas c,float x,float y,float size){
        if(size<.1f)return;
        c.save();c.translate(x,y);c.rotate(-12);c.scale(size,size);
        ink.setColor(0xfffff1cd);ink.setStyle(Paint.Style.FILL);
        c.drawPath(star,ink);c.restore();
    }

    private void snowfall(Canvas c,float cx,float cy,float unit){
        float visibility=ease(.08f,.20f)*(1-ease(.86f,.99f));
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(0xfffff3d9);
        for(int i=0;i<snowX.length;i++){
            float y=cy+(-.42f+snowY[i]+time*snowSpeed[i])*unit;
            float x=cx+snowX[i]*unit+(float)sin(time*5+i*1.7f)*unit*.012f;
            float twinkle=.68f+.32f*(float)sin(time*11+i*2.1f);
            ink.setAlpha((int)(118*visibility*twinkle));
            c.drawCircle(x,y,unit*snowRadius[i],ink);
        }
    }

    private void wordmark(Canvas c,float cx,float cy,float size,float unit){
        float alpha=ease(.16f,.29f)*(1-ease(.58f,.72f));
        if(alpha<=0)return;
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(Color.argb((int)(238*alpha),255,239,210));
        ink.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTextSize(unit*.052f);
        c.drawText("HIPPO",cx,cy+size*.5f+unit*.11f,ink);
    }

    // Top and bottom sheets slide past one another, exposing a negative of the mark.
    private void sheet(Canvas c,boolean bottom,float progress,float size){
        if(progress<=0)return;
        float unit=min(width,height),cx=width*.5f,cy=height*.5f;
        float seam=cy+unit*.015f-(1-progress)*(cy+width*.22f);
        c.save();
        if(bottom)c.rotate(180,cx,cy);
        c.translate(0,seam);
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(0xffffebca);
        // Let the torn edge disappear briefly when the two prints line up.
        ink.setAlpha((int)(255*(1-ease(.30f,.39f)+ease(.48f,.55f))));
        c.translate(0,unit*.019f);c.drawPath(paper,ink);c.translate(0,-unit*.019f);
        c.clipPath(paper);
        c.translate(0,-seam);
        c.drawColor(Ui.ORANGE);
        // Oversized cropped outline prints along the outside edges.
        c.save();
        c.translate(cx+unit*(.27f-time*.55f),-.01f*height);
        c.rotate(-14);
        logo(c,0,0,unit*1.52f,0x9b240f0b,unit*.0035f);
        logo(c,0,-unit*.042f,unit*1.52f,0x66240f0b,unit*.002f);
        c.restore();
        if(bottom)c.rotate(180,cx,cy);
        // Each half of the H registers independently, then locks into place.
        float offset=(bottom?1:-1)*(1-ease(.19f,.36f))*unit*.36f;
        float shift=unit*.018f*(1-ease(.47f,.6f));
        logo(c,cx+offset+shift,cy+shift,size,0xffffedc9,0);
        logo(c,cx+offset,cy,size,Ui.BG,0);
        c.drawRect(0,0,width,height,print);
        c.restore();
    }

    @Override protected void onDraw(Canvas c){
        float unit=min(width,height),cx=width*.5f,cy=height*.5f;
        float move=ease(.67f,.99f),fade=ease(.73f,.97f);
        float size=144*getResources().getDisplayMetrics().density;
        size+=(unit*.65f-size)*ease(0,.28f);
        size-=unit*.079f*ease(.29f,.43f);
        size-=unit*.24f*ease(.51f,.72f);
        c.drawColor(Color.argb((int)(255*(1-fade)),12,12,14));
        mark.getLocationInWindow(target);getLocationInWindow(origin);
        float endX=target[0]-origin[0]+mark.getWidth()/2f;
        float endY=target[1]-origin[1]+mark.getHeight()/2f;
        logo(c,cx+(endX-cx)*move,cy+(endY-cy)*move,size+(mark.size-size)*move,Ui.ORANGE,0);
        sheet(c,false,ease(.01f,.25f)-ease(.51f,.71f),size);
        sheet(c,true,ease(.055f,.29f)-ease(.55f,.75f),size);
        glint(c,cx+.30f*unit,cy-.24f*unit,.068f*unit*(ease(.28f,.38f)-ease(.41f,.54f)));
        glint(c,cx-.32f*unit,cy+.21f*unit,.037f*unit*(ease(.34f,.44f)-ease(.46f,.55f)));
        snowfall(c,cx,cy,unit);
        wordmark(c,cx,cy,size,unit);
    }

    @Override protected void onDetachedFromWindow(){
        clock.removeAllListeners();
        clock.cancel();
        mark.setAlpha(1);
        super.onDetachedFromWindow();
    }
}
