/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.content.Context;
import android.opengl.*;
import android.os.*;
import java.nio.*;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
/** Lit, translucent 3D ribbon mesh. Rendering stops with the activity. */
final class ArmppleWaveFallback extends GLSurfaceView implements GLSurfaceView.Renderer {
    private final Handler clock=new Handler(Looper.getMainLooper());
    private boolean running,animated;private final boolean visible;private int program,count,backdrop;private FloatBuffer mesh;
    private final FloatBuffer quad=ByteBuffer.allocateDirect(8*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final float[] matrix=new float[16],projection=new float[16],camera=new float[16];
    private final float[] tint=new float[3];private final float speed;
    private final Runnable tick=new Runnable(){public void run(){if(!running)return;requestRender();if(animated)clock.postDelayed(this,33);}};
    ArmppleWaveFallback(Context c){super(c);setEGLContextClientVersion(2);setRenderer(this);setRenderMode(RENDERMODE_WHEN_DIRTY);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        android.content.SharedPreferences p=c.getSharedPreferences("cosma",0);visible=p.getBoolean("wave_enabled",true);animated=PocketUi.motion(c)&&visible;speed=p.getInt("wave_speed",45)/45f;
        int color=android.graphics.Color.HSVToColor(new float[]{p.getInt("theme_hue",205),.64f,1});tint[0]=android.graphics.Color.red(color)/255f;tint[1]=android.graphics.Color.green(color)/255f;tint[2]=android.graphics.Color.blue(color)/255f;
        quad.put(new float[]{-1,-1,1,-1,-1,1,1,1}).position(0);
        float[] data=new float[64*32*6*2];int n=0;for(int x=0;x<64;x++)for(int z=0;z<32;z++)for(int k:new int[]{0,1,2,2,1,3}){data[n++]=-4+(x+(k%2))*8f/64;data[n++]=-.65f+(z+(k/2))*1.3f/32;}count=n/2;mesh=ByteBuffer.allocateDirect(n*4).order(ByteOrder.nativeOrder()).asFloatBuffer();mesh.put(data).position(0);
    }
    @Override public void onResume(){super.onResume();running=true;clock.post(tick);}
    @Override public void onPause(){running=false;clock.removeCallbacks(tick);super.onPause();}
    private int shader(int type,String code){int s=GLES20.glCreateShader(type);GLES20.glShaderSource(s,code);GLES20.glCompileShader(s);int[] ok={0};GLES20.glGetShaderiv(s,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0){GLES20.glDeleteShader(s);return 0;}return s;}
    public void onSurfaceCreated(GL10 unused,EGLConfig cfg){
        int bv=shader(GLES20.GL_VERTEX_SHADER,"attribute vec2 p; varying vec2 uv;void main(){uv=p*.5+.5;gl_Position=vec4(p,0.,1.);}");
        int bf=shader(GLES20.GL_FRAGMENT_SHADER,"precision mediump float; varying vec2 uv; uniform vec3 tint;void main(){float glow=pow(1.-uv.y,1.6);vec3 col=vec3(.008,.012,.025)+tint*(.018+glow*.28);gl_FragColor=vec4(col,1.);}");
        if(bv!=0&&bf!=0){backdrop=GLES20.glCreateProgram();GLES20.glAttachShader(backdrop,bv);GLES20.glAttachShader(backdrop,bf);GLES20.glLinkProgram(backdrop);GLES20.glDeleteShader(bv);GLES20.glDeleteShader(bf);int[] valid={0};GLES20.glGetProgramiv(backdrop,GLES20.GL_LINK_STATUS,valid,0);if(valid[0]==0){GLES20.glDeleteProgram(backdrop);backdrop=0;}}
        int v=shader(GLES20.GL_VERTEX_SHADER,"attribute vec2 p; uniform mat4 m; uniform float t; varying vec3 n; varying float edge; void main(){float a=p.x*1.6+p.y*.8+t;float b=p.y*2.5-p.x*.7+t*.7;float h=sin(a)*.27+cos(b)*.15;n=normalize(vec3(-cos(a)*.432-sin(b)*.105,1.,-cos(a)*.216+sin(b)*.375));edge=1.-pow(abs(p.x)/4.,3.);gl_Position=m*vec4(p.x,h-.45,p.y,1.);}");
        int f=shader(GLES20.GL_FRAGMENT_SHADER,"precision mediump float; uniform vec3 tint; varying vec3 n; varying float edge; void main(){float light=max(dot(normalize(n),normalize(vec3(-.3,1.,.8))),0.);float shine=pow(light,22.);vec3 col=mix(tint,vec3(.86,.94,1.),.78)+vec3(shine*.25);gl_FragColor=vec4(col,clamp(edge*(.065+shine*.18),0.,.32));}");
        if(v==0||f==0)return;program=GLES20.glCreateProgram();GLES20.glAttachShader(program,v);GLES20.glAttachShader(program,f);GLES20.glLinkProgram(program);GLES20.glDeleteShader(v);GLES20.glDeleteShader(f);int[] ok={0};GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,ok,0);if(ok[0]==0){GLES20.glDeleteProgram(program);program=0;}
    }
    public void onSurfaceChanged(GL10 unused,int w,int h){GLES20.glViewport(0,0,w,h);Matrix.perspectiveM(projection,0,48,w/(float)Math.max(1,h),.1f,30);Matrix.setLookAtM(camera,0,0,2.4f,5.2f,0,-.25f,0,0,1,0);Matrix.multiplyMM(matrix,0,projection,0,camera,0);}
    public void onDrawFrame(GL10 unused){GLES20.glClearColor(.018f+tint[0]*.015f,.028f+tint[1]*.02f,.065f+tint[2]*.025f,1);GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);if(backdrop!=0){GLES20.glDisable(GLES20.GL_BLEND);GLES20.glUseProgram(backdrop);int bp=GLES20.glGetAttribLocation(backdrop,"p");GLES20.glEnableVertexAttribArray(bp);GLES20.glVertexAttribPointer(bp,2,GLES20.GL_FLOAT,false,0,quad);GLES20.glUniform3fv(GLES20.glGetUniformLocation(backdrop,"tint"),1,tint,0);GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);GLES20.glDisableVertexAttribArray(bp);}
        if(program==0||!visible)return;GLES20.glUseProgram(program);GLES20.glEnable(GLES20.GL_BLEND);GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);int pos=GLES20.glGetAttribLocation(program,"p");GLES20.glEnableVertexAttribArray(pos);GLES20.glVertexAttribPointer(pos,2,GLES20.GL_FLOAT,false,0,mesh);GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program,"m"),1,false,matrix,0);GLES20.glUniform3fv(GLES20.glGetUniformLocation(program,"tint"),1,tint,0);float time=animated?(SystemClock.uptimeMillis()%300000)/4000f*speed:1.2f;for(int layer=0;layer<3;layer++){GLES20.glUniform1f(GLES20.glGetUniformLocation(program,"t"),time+layer*1.8f);GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,count);}}
}
