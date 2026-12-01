/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.content.*;
import android.media.*;
import android.os.*;
/** Quiet, optional home-only pads with smooth entry and a short exit fade. */
final class ArmppleAmbience {
    private final Context context;private final AudioManager manager;private MediaPlayer player;private AudioFocusRequest focus;private VolumeShaper fadeIn;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    ArmppleAmbience(Context c){context=c;manager=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE);}
    private VolumeShaper ramp(MediaPlayer p,boolean in,long duration){VolumeShaper shape=p.createVolumeShaper(new VolumeShaper.Configuration.Builder().setDuration(duration).setCurve(new float[]{0,1},in?new float[]{0,1}:new float[]{1,0}).setInterpolatorType(VolumeShaper.Configuration.INTERPOLATOR_TYPE_CUBIC).build());shape.apply(VolumeShaper.Operation.PLAY);return shape;}
    void update(boolean home){SharedPreferences p=context.getSharedPreferences("cosma",0);if(!home||!p.getBoolean("home_ambience",false)||p.getInt("ambience_volume",35)==0){stop();return;}if(player!=null){float volume=p.getInt("ambience_volume",35)/100f;player.setVolume(volume,volume);return;}
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).setWillPauseWhenDucked(true).setOnAudioFocusChangeListener(change->{if(change<0)stop(false);}).build();
        if(manager==null||manager.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){focus=null;return;}
        try{MediaPlayer next=new MediaPlayer();player=next;next.setAudioAttributes(attrs);try(android.content.res.AssetFileDescriptor fd=context.getAssets().openFd("cosma/audio/archive-room.wav")){next.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());}next.setLooping(true);next.setOnErrorListener((mp,what,extra)->{stop(false);return true;});next.prepare();float volume=p.getInt("ambience_volume",35)/100f;next.setVolume(volume,volume);try{fadeIn=ramp(next,true,2000);}catch(RuntimeException ignored){}next.start();}catch(Exception e){stop(false);android.util.Log.w("ARMpple","Home ambience unavailable",e);}
    }
    void stop(){stop(true);}
    private void stop(boolean fade){MediaPlayer old=player;player=null;VolumeShaper entry=fadeIn;fadeIn=null;AudioFocusRequest oldFocus=focus;focus=null;
        if(old!=null){old.setOnErrorListener(null);VolumeShaper out=null;if(fade){try{out=ramp(old,false,180);}catch(RuntimeException ignored){}}
            final VolumeShaper exit=out;Runnable release=()->{try{if(entry!=null)entry.close();if(exit!=null)exit.close();}catch(RuntimeException ignored){}old.release();};if(exit!=null)handler.postDelayed(release,200);else release.run();}
        if(manager!=null&&oldFocus!=null)manager.abandonAudioFocusRequest(oldFocus);
    }
}
