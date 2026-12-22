package in.hippo.player;
import android.graphics.*;
import static java.lang.Math.*;

// Five interactive studies. All measurements are in a 1000-unit square.
final class Scenes {
    static final int[] COLORS={0xffff8533,0xfffc56c7,0xff47edff,0xff9c75ff,0xff60deff};
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final float[] dust=new float[4800];
    private final float[] edge=new float[6];
    private final int[] flower={0xff8358ff,0xffeb3fd8,0xffff5b92,0xffff8b59,0xffffce84};
    private float bass,mid,air,t,spin,tilt;
    private float[] eq;
    private Canvas c;
    Scenes(){
        java.util.Random r=new java.util.Random(51);
        for(int i=0;i<dust.length;i++)dust[i]=r.nextFloat();
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
    }
    private float s(double v){return (float)sin(v);}
    private float k(double v){return (float)cos(v);}
    private int col(int rgb,float a){return (max(0,min(255,(int)a))<<24)|(rgb&0xffffff);}
    private void dot(float x,float y,float r,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawCircle(x,y,r,p);
    }
    private void stroke(int color,float width){
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setColor(color);c.drawPath(path,p);
    }
    private void line(float x,float y,float xx,float yy,int color,float width){
        p.setColor(color);p.setStrokeWidth(width);c.drawLine(x,y,xx,yy,p);
    }
    private void halo(float x,float y,float r,int rgb,float alpha){
        p.setShader(new RadialGradient(x,y,r,col(rgb,alpha),col(rgb,0),Shader.TileMode.CLAMP));
        dot(x,y,r,Color.WHITE);p.setShader(null);
    }
    private void ring(float x,float y,float r,int color,float width){
        p.setStyle(Paint.Style.STROKE);p.setColor(color);p.setStrokeWidth(width);c.drawCircle(x,y,r,p);
    }
    void draw(Canvas canvas,int mode,float unit,double phase,double horizontal,double vertical,float[] data){
        c=canvas;eq=data;t=(float)phase;spin=(float)horizontal-.15f;tilt=(float)vertical-.32f;
        bass=(data[0]+data[1]+data[2])/3;mid=(data[4]+data[5])/2;air=(data[7]+data[8]+data[9])/3;
        c.save();c.scale(unit/1000,unit/1000);
        switch(mode){
            case 3 -> eclipse();
            case 4 -> bloom();
            case 5 -> metro();
            case 6 -> tunnel();
            case 7 -> jelly();
        }
        c.restore();c=null;
    }

    // The rear half of the disk bends up around the shadow. The front half passes over it.
    private void eclipse(){
        c.rotate(-18+spin*47);
        float radius=166+bass*38,angle=.22f+.19f*s(tilt+.23f*s(t*.58));
        halo(0,0,440,0xff6209,98);
        for(int half=0;half<2;half++){
            if(half==1){
                for(int i=14;i>=1;i--)ring(0,0,radius+i*1.9f,col(0xff710b,100-i*6),4);
                dot(0,0,radius,0xff080507);
                ring(0,0,radius,0xffffbc53,7);
                ring(0,0,radius+1,0xfffffbd8,2.5f);
                ring(0,0,radius-9,0x88ff6f1b,1.6f);
            }
            for(int row=0;row<84;row++){
                float f=row/84f,r=radius*1.06f+f*f*350;
                float intensity=(1-f)*(.48f+.52f*dust[row]);
                path.reset();
                for(int i=0;i<=120;i++){
                    double a=PI*i/120;
                    float x=r*k(a),z=r*s(a);
                    float bend=half==0?(.93f*radius)*s(a)*s(a)*(1-f):0;
                    float y=(half==0?-1:1)*z*angle-bend+3*s(5*a+f*12-t*1.9)+4*eq[row%10];
                    if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
                }
                stroke(col(row%9==0?0xffffe5a6:0xff7916,200*intensity+12),row%7==0?3:1.35f);
            }
            for(int i=0;i<4500;i+=3){
                float f=dust[i],r=radius*1.04f+f*390;
                double a=(dust[i+1]*PI+t*(.7-f*.42))%PI;
                float x=r*k(a),y=r*s(a)*angle+(dust[i+2]-.5f)*(15+55*f);
                if(half==0)y=-y-.93f*radius*s(a)*s(a)*(1-f);
                dot(x,y,.5f+2.5f*dust[i+2],col(i%5==0?0xffffffca:0xffff8d33,225-165*f));
            }
        }
        halo(-radius,0,80,0xff8615,200);halo(radius,0,80,0xff8615,200);
        line(-430,2,430,2,0x99ffb43b,1.8f);
    }

    // Nested ribbons rotate in opposite directions, each with its own band envelope.
    private void bloom(){
        c.rotate(spin*60+t*6);c.scale(1,.91f+.09f*k(tilt*2));
        halo(0,0,450,0xff1d9b,60);
        for(int layer=0;layer<5;layer++){
            int count=10-layer;
            float size=(425-69*layer)*(1+.09f*bass);
            double turn=layer*.51+tilt*.37+(layer%2==0?1:-1)*(.12*s(t*.6)+.02*t);
            for(int leaf=0;leaf<count;leaf++){
                double a=turn+leaf*2*PI/count;
                float maxLen=size*(.94f+.08f*s(a*3+t)+.19f*eq[leaf]);
                for(int j=0;j<23;j++){
                    float q=j/11f-1;
                    path.reset();
                    for(int i=0;i<=52;i++){
                        float f=i/52f,fold=s(f*PI);
                        float r=maxLen*(.06f+.94f*f-.12f*q*q*f);
                        double theta=a+.5*f+.22*s(f*PI+t*.36+layer)
                            +q*fold*(.42+layer*.032)+.07*tilt;
                        float z=fold*k(a+q+tilt);
                        float x=r*k(theta),y=r*s(theta)+z*size*.14f;
                        if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
                        if(i%7==0&&j%4==0)dot(x,y,1.7f,col(0xfffee8ff,100+120*f));
                    }
                    stroke(col(flower[layer],(j%5==0?190:77)+55*mid),j%5==0?2.3f:1.4f);
                }
            }
        }
        halo(0,0,95,0xffca70,230);
        for(int i=0;i<210;i++){
            float r=(float)sqrt(i)*3.6f;
            dot(r*k(i*2.4+t),r*s(i*2.4+t),2.3f,0xffffefb0);
        }
    }

    private void quad(float x,float y,float a,float b,float d,float e,float f,float g,int color){
        path.reset();path.moveTo(x,y);path.lineTo(a,b);path.lineTo(d,e);path.lineTo(f,g);path.close();
        p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawPath(path,p);
    }
    // Isometric skyline. Rotate the ground plane, then draw buildings back to front.
    private final int[] order=new int[121];
    private final float[] depth=new float[121],xpos=new float[121];
    private void metro(){
        float a=.71f+spin+.12f*s(t*.5),elev=.43f+.22f*s(tilt);
        float sunY=-213+35*s(tilt);
        halo(0,sunY,300,0xff3168,125);
        p.setShader(new LinearGradient(0,sunY-143,0,sunY+143,0xffffb83f,0xffe72985,Shader.TileMode.CLAMP));
        for(int i=-142;i<143;i++){
            if(i>0&&i%16<i/13+2)continue;
            float dx=(float)sqrt(143*143-i*i);
            line(-dx,sunY+i,dx,sunY+i,Color.WHITE,1.65f);
        }
        p.setShader(null);
        float ux=k(a)*57,uy=s(a)*57,vx=-s(a)*57,vy=k(a)*57;
        for(int i=0;i<121;i++){
            int x=i%11-5,z=i/11-5;
            xpos[i]=x*ux+z*vx;depth[i]=x*uy+z*vy;
            int j=i;
            while(j>0&&depth[order[j-1]]>depth[i]){order[j]=order[j-1];j--;}
            order[j]=i;
        }
        float dx=ux*.41f,dy=uy*elev*.41f,ex=vx*.41f,ey=vy*elev*.41f;
        for(int idx:order){
            float x=xpos[idx],y=158+depth[idx]*elev;
            float power=eq[idx%10];
            float h=18+22*s(t*1.5+idx)*power+(float)pow(dust[idx],3)*(255+105*power)+83*power;
            if(idx%11==5||idx/11==5)h=6+18*air;
            float top=y-h;
            int neon=idx%7==0?0xfffe4595:idx%3==0?0xff796bff:0xff26efff;
            float sign=dy<0?-1:1,sign2=ey<0?-1:1;
            float fx=x+dx*sign+ex*sign2,fy=top+abs(dy)+abs(ey);
            float lx=fx-2*dx*sign,ly=fy-2*abs(dy),rx=fx-2*ex*sign2,ry=fy-2*abs(ey);
            quad(fx,fy,lx,ly,lx,ly+h,fx,fy+h,0xff11112c);
            quad(fx,fy,rx,ry,rx,ry+h,fx,fy+h,0xff080c19);
            quad(fx,fy,rx,ry,2*x-fx,2*top-fy,lx,ly,col(neon,160));
            stroke(neon,1.8f);
            line(fx,fy,fx,fy+h,col(neon,133),1.3f);
            for(int step=8;step<h-3;step+=9){
                if(dust[(idx*9+step)%900]<.63f)
                    line(fx,fy+step,lx,ly+step,col(neon,170),2.2f);
                if(step%4==0)line(fx,fy+step,rx,ry+step,col(neon,85),1.6f);
            }
            if(h>198){line(x,top,x,top-28,neon,1.5f);dot(x,top-28,3,Color.WHITE);}
        }
    }
    private void tunnel(){
        float cx=116*s(spin)+22*s(t*.8),cy=127*s(tilt)-28;
        halo(cx,cy,245,0x8244ff,182);
        c.translate(cx,cy);
        for(int j=0;j<42;j++){
            float f=((j+t*4)%42)/42f;
            float r=22+(float)pow(f,3)*670;
            double angle=spin*.72-.35+.76*f+.11*sin(6*f+t)+.18*tilt;
            float bx=-cx*f,by=-cy*f;
            for(int i=0;i<3;i++){
                double a=angle+i*PI*2/3-PI/2;
                edge[2*i]=bx+r*k(a);edge[2*i+1]=by+r*s(a);
            }
            for(int i=0;i<3;i++){
                int u=2*i,v=2*((i+1)%3);
                int rgb=i==0?0xff6e58ff:i==1?0xfff241e6:0xff39eaff;
                float light=j%6==0?1:j%3==0?.50f:.19f;
                float w=(1+f*3+bass*3)*light;
                line(edge[u],edge[u+1],edge[v],edge[v+1],col(rgb,32*light),w*6);
                line(edge[u],edge[u+1],edge[v],edge[v+1],col(rgb,255*light),w*1.8f);
                if(j%6==0)line(edge[u],edge[u+1],edge[v],edge[v+1],0xccffffff,w*.38f);
            }
        }
        for(int i=0;i<1800;i+=3){
            double a=dust[i]*2*PI+spin*.7;
            float r=(dust[i+1]*750+t*146)%750,dr=r*(.025f+dust[i+2]*.18f+air*.16f);
            line(r*k(a),r*s(a),(r+dr)*k(a),(r+dr)*s(a),col(i%2==0?0xff53dfff:0xffba7dff,25+130*dust[i+2]),.7f+dust[i]*1.5f);
        }
        halo(0,0,70,0xffe2ff,176);dot(0,0,7,Color.WHITE);
    }

    private void jelly(){
        c.rotate(-13+24*s(spin));c.translate(0,-125+29*s(1.6*t));
        halo(0,0,410,0x0477ff,83);
        double view=.27+.41*s(tilt);
        float width=276+24*s(t*2.4)+40*bass;
        // Streamers lag progressively farther behind the bell.
        for(int j=0;j<69;j++){
            double a=j*2.4+spin+t*.4;
            float length=239+dust[j]*367;
            float base=k(a)*width*(.18f+.68f*dust[j+200]);
            path.reset();
            for(int i=0;i<=100;i++){
                float f=i/100f;
                float x=base*(1-.42f*f)+f*(103*s(5*f-t*1.4)+55*s(a+f*10-t))+21*s(f*15-a-t*1.1)+30*f*s(tilt);
                float y=f*length+35*s(a)+14*s(f*11-t+a);
                if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
                if(i%5==0&&j%4==0)dot(x,y,2.7f*(1-f)+1,col(0xffe1fbff,225-160*f));
            }
            int rgb=j%5==0?0xffff6de0:0xff61dfff;
            if(j%4==0)stroke(col(rgb,25),9);
            stroke(col(rgb,70+98*dust[j]),.9f+2*dust[j+80]);
        }
        for(int j=0;j<98;j++){
            double lat=(j/97.)*PI*.53;
            path.reset();
            for(int i=0;i<=126;i++){
                double a=i*PI/63+spin+t*.24;
                float r=width*s(lat)*(1+.038f*s(a*14+t*2)+.04f*eq[i%10]);
                float x=k(a)*r;
                float y=-k(lat)*(204+27*mid)+s(a)*r*(float)view+14*s(a*9+t*2)*s(lat);
                if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
                if(j%3==0&&i%3==0)dot(x,y,1.65f,col(0xffeaffff,140+75*s(a)));
            }
            stroke(col(j>88?0xffff95db:0xff57e8ff,j%8==0?170:47),j%8==0?1.9f:1.05f);
        }
        halo(0,-78,133,0xa1ffff,172);
    }
}
