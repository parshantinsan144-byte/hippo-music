void main(){
    vec2 sun=vec2(0.,-213.+35.*sin(tilt));
    if(pass==0){sprite(sun,vec2(300.),vec3(1.,.19,.41),.49);return;}
    if(pass==1){sprite(sun,vec2(143.),vec3(1.),1.);return;}
    float a=.71+spin+.12*sin(t*.5),e=.43+.22*sin(tilt);
    vec2 base=turn(vec2(row%11-5,row/11-5)*57.,a);
    float power=levels[row%10],v=hash(row);
    float h=18.+22.*sin(t*1.5+float(row))*power+v*v*v*(255.+105.*power)+83.*power;
    if(row%11==5||row/11==5)h=6.+18.*air;
    vec2 u=dir(a)*23.37,d=vec2(-u.y,u.x);
    u.y*=e;d.y*=e;
    if(u.y<0.)u=-u;
    if(d.y<0.)d=-d;
    vec2 top=vec2(base.x,158.+base.y*e-h);
    vec3 neon=row%7==0?vec3(1.,.27,.58):row%3==0?vec3(.47,.42,1.):vec3(.15,.94,1.);
    vec2 pos;
    if(pass==3){
        pos=top-vec2(0.,28.*float(id));
        drawAt(pos,neon,h>198.?1.:0.,1.);
    }else{
        int face=id/6;
        const vec2 corners[6]=vec2[6](vec2(0),vec2(1,0),vec2(0,1),vec2(1,0),vec2(1),vec2(0,1));
        vec2 coord=corners[id%6];
        pos=top+u+d-2.*coord.x*(face==1?d:u);
        if(face==2)pos-=2.*coord.y*d;
        else pos.y+=coord.y*h;
        drawAt(pos,neon,1.,1.);
        uv=vec2(coord.x,face==2?-1.-coord.y:coord.y*h);
    }
    gl_Position.z=-base.y/600.;
}
