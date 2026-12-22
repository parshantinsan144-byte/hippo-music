#version 300 es
precision mediump float;
in lowp vec4 color;
in mediump vec2 uv;
uniform int brush;
out vec4 pixel;
void main(){
    pixel=color;
    if(brush==1){
        vec2 d=2.*gl_PointCoord-1.;
        pixel.a*=1.-smoothstep(.40,1.,dot(d,d));
    }else if(brush==2){
        pixel.a*=max(0.,1.-length(uv));
    }else if(brush==3){
        float r=length(uv);
        pixel.a*=1.-smoothstep(.985,1.,r);
        if(uv.y>0.&&mod(uv.y*143.,16.)<uv.y*11.+2.)pixel.a=0.;
        pixel.rgb=mix(vec3(1.,.72,.25),vec3(.96,.11,.56),.5+.5*uv.y);
    }else if(brush==5){
        if(uv.y<0.){
            vec2 m=abs(vec2(uv.x-.5,uv.y+1.5));
            pixel.rgb*=max(m.x,m.y)>.45?1.:.64;
        }else{
            float window=step(mod(uv.y,9.),2.)*step(.44,fract(floor(uv.y/9.)*.618));
            pixel.rgb=vec3(.04,.04,.09)+pixel.rgb*max(window*.55,step(uv.x,.035)*.6);
        }
    }else if(brush==4){
        float r=length(uv)*1.19;
        pixel.rgb=mix(vec3(.032,.018,.024),vec3(1.,.52,.06),smoothstep(.966,1.,r));
        pixel.rgb+=vec3(.65,.6,.55)*(1.-smoothstep(.002,.02,abs(r-1.)));
        pixel.a*=1.-smoothstep(1.,1.18,r);
    }
}

