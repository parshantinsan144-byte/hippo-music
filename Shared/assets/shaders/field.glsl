void main(){
    if(pass==0){sprite(vec2(0),vec2(690.,570.),accent,.28);return;}
    float r=mod(float(id*71),241.)/240.+.05;
    float a=float(id)*TAU/240.;
    vec2 v=vec2(sin(a),cos(a))*r*viewSize*.61/unit();
    drawAt(v,accent,(40.+mod(float(id*73),115.))/255.,2.+float(id%3)*2.+4.*levels[id%10]);
}
