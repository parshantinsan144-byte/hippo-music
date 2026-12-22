void main(){
    float radius=166.+bass*38.;
    float angle=.22+.19*sin(tilt+.23*sin(t*.58));
    float roll=radians(-18.+spin*47.);
    vec3 orange=vec3(1.,.47,.09);
    if(pass==0){sprite(vec2(0.),vec2(440.),vec3(1.,.38,.04),.38);return;}
    if(pass==3){sprite(vec2(0.),vec2(radius*1.19),orange,1.);return;}
    if(pass==6){sprite(turn(vec2(row==0?-radius:radius,0.),roll),vec2(80.),orange,.82);return;}
    bool rear=pass<3;
    float f,r,a,offset,opacity,size;
    vec3 rgb;
    if(pass==1||pass==4){
        f=float(row)/84.;r=radius*1.06+f*f*350.;a=PI*float(id)/120.;
        offset=3.*sin(5.*a+f*12.-t*1.9)+4.*levels[row%10];
        opacity=.055+.92*(1.-f)*(.48+.52*hash(row));
        rgb=row%9==0?vec3(1.,.9,.65):orange;size=1.;
    }else{
        f=hash(id*3);r=radius*1.04+f*390.;
        a=mod(hash(id*3+1)*PI+t*(.7-f*.42),PI);
        offset=(hash(id*3+2)-.5)*(15.+55.*f);
        opacity=.9-.64*f;size=1.+5.*hash(id*3+2);
        rgb=id%5==0?vec3(1.,1.,.79):vec3(1.,.55,.20);
    }
    vec2 pos=dir(a)*r;
    pos.y=pos.y*angle*(rear?-1.:1.)+offset;
    if(rear)pos.y-=.93*radius*sin(a)*sin(a)*(1.-f);
    drawAt(turn(pos,roll),rgb,opacity,size);
}
