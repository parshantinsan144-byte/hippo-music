void main(){
    vec2 center=vec2(116.*sin(spin)+22.*sin(t*.8),127.*sin(tilt)-28.);
    if(pass==0){sprite(center,vec2(245.),accent,.72);return;}
    if(pass==3){sprite(center,vec2(70.),vec3(1.,.88,1.),.76);return;}
    if(pass==2){
        float a=hash(row*3)*TAU+spin*.7;
        float r=mod(hash(row*3+1)*750.+t*146.,750.);
        float power=hash(row*3+2);
        r*=1.+float(id)*(.025+power*.18+air*.16);
        drawAt(center+dir(a)*r,row%2==0?vec3(.33,.87,1.):vec3(.72,.49,1.),.1+.51*power,1.);
        return;
    }
    int j=row/3,i=row%3;
    float f=mod(float(j)+t*4.,42.)/42.;
    float r=22.+f*f*f*670.;
    float angle=spin*.72-.35+.76*f+.11*sin(6.*f+t)+.18*tilt+float(i)*TAU/3.-PI/2.;
    vec2 p=dir(angle),q=dir(angle+TAU/3.);
    float light=j%6==0?1.:j%3==0?.5:.19;
    float w=(1.+f*3.+bass*3.)*light;
    float side=float(id/2)*2.-1.;
    vec2 pos=center*(1.-f)+r*(id%2==0?p:q)+side*(p+q)*w*(pass==1?.94:3.);
    vec3 rgb=i==0?vec3(.43,.35,1.):i==1?vec3(.95,.25,.90):vec3(.22,.92,1.);
    drawAt(pos,rgb,light*(pass==1?1.:.16),1.);
}
