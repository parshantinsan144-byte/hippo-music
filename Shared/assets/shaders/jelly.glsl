void main(){
    float roll=radians(-13.+24.*sin(spin));
    vec2 center=turn(vec2(0.,-125.+29.*sin(1.6*t)),roll);
    if(pass==0){sprite(center,vec2(410.),vec3(.02,.47,1.),.33);return;}
    if(pass==5){sprite(center+turn(vec2(0.,-78.),roll),vec2(133.),vec3(.63,1.,1.),.68);return;}
    float width=276.+24.*sin(t*2.4)+40.*bass;
    vec2 pos;vec3 rgb;float alpha,size;
    if(pass<=2){
        int j=pass==1?row:row*4;
        float a=float(j)*2.4+spin+t*.4;
        float len=239.+hash(j)*367.;
        float base=cos(a)*width*(.18+.68*hash(j+200));
        float f=pass==1?float(id)/100.:float(id)/20.;
        pos.x=base*(1.-.42*f)+f*(103.*sin(5.*f-t*1.4)+55.*sin(a+f*10.-t))+21.*sin(f*15.-a-t*1.1)+30.*f*sin(tilt);
        pos.y=f*len+35.*sin(a)+14.*sin(f*11.-t+a);
        rgb=pass==2?vec3(.88,.98,1.):j%5==0?vec3(1.,.43,.88):vec3(.38,.87,1.);
        alpha=pass==2?.88-.63*f:.32+.58*hash(j);size=5.4*(1.-f)+2.;
    }else{
        int i=pass==3?id:id*3,j=pass==3?row:row*3;
        float lat=float(j)/97.*PI*.53,a=float(i)*PI/63.+spin+t*.24;
        float r=width*sin(lat)*(1.+.038*sin(a*14.+t*2.)+.04*levels[i%10]);
        pos=vec2(cos(a)*r,-cos(lat)*(204.+27.*mid)+sin(a)*r*(.27+.41*sin(tilt))+14.*sin(a*9.+t*2.)*sin(lat));
        rgb=pass==4?vec3(.92,1.,1.):j>88?vec3(1.,.58,.86):vec3(.34,.91,1.);
        alpha=pass==4?.55+.29*sin(a):j%8==0?.86:.22;size=3.6;
    }
    drawAt(center+turn(pos,roll),rgb,alpha,size);
}
