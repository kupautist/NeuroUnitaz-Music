package app.neurounitaz.demo;
import android.media.*;
import android.webkit.*;
import android.provider.MediaStore;
import android.content.*;
import android.net.Uri;
import android.database.Cursor;
import org.json.*;
import java.util.*;
import java.io.*;

public class Player extends WebViewClient {
 final Main m;
 final Uri base=MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
 final Set<Long> ids=Collections.synchronizedSet(new HashSet<Long>());
 volatile MediaPlayer mp;
 volatile boolean ready,want;
 volatile long selected;
 volatile int length;
 volatile int pendingSeek;
 int played,last;
 boolean counted,ducked,resumeOnGain;
 final AudioManager audio;
 final AudioFocusRequest focus;
 boolean focused;
 final SharedPreferences playback;
 final android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
 final Runnable libChanged=()->event("if(typeof onLibraryChanged==='function')onLibraryChanged()");
 final android.database.ContentObserver libObserver=new android.database.ContentObserver(h){
  public void onChange(boolean self){h.removeCallbacks(libChanged);h.postDelayed(libChanged,1500);}
 };
 final BroadcastReceiver unplug=new BroadcastReceiver(){
  public void onReceive(Context c,Intent intent){resumeOnGain=false;silence();}
 };
 Player(Main main){
  m=main;audio=m.getSystemService(AudioManager.class);
  playback=m.getSharedPreferences("playback",0);
  focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
   .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
   .setOnAudioFocusChangeListener(change->{
    if(change==AudioManager.AUDIOFOCUS_GAIN){
     if(ducked&&ready&&mp!=null){mp.setVolume(1f,1f);ducked=false;}
     if(resumeOnGain){
      resumeOnGain=false;want=true;
      if(ready&&mp!=null)mp.start();
      refresh();event("playing=true;draw()");
     }
    }else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT){
     if(want&&ready&&mp!=null&&mp.isPlaying()){resumeOnGain=true;want=false;mp.pause();refresh();event("playing=false;draw()");}
    }else if(change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK){
     if(ready&&mp!=null){mp.setVolume(0.25f,0.25f);ducked=true;}
    }else if(change==AudioManager.AUDIOFOCUS_LOSS){
     resumeOnGain=false;ducked=false;silence();
    }
   }).build();
  IntentFilter f=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
  if(android.os.Build.VERSION.SDK_INT>=33)m.registerReceiver(unplug,f,Context.RECEIVER_EXPORTED);else m.registerReceiver(unplug,f);
  try{m.getContentResolver().registerContentObserver(base,true,libObserver);}catch(Exception ignored){}
 }
 public void onPageFinished(WebView view,String url){m.widgetCommand();}
 void detach(){
  m.unregisterReceiver(unplug);
  try{m.getContentResolver().unregisterContentObserver(libObserver);}catch(Exception ignored){}
  h.removeCallbacks(libChanged);
 }
 void abandon(){if(focused)audio.abandonAudioFocusRequest(focus);focused=false;}
 boolean focusMusic(){return focused||(focused=audio.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED);}
 void silence(){
  want=false;
  if(ready&&mp!=null&&mp.isPlaying())mp.pause();
  abandon();refresh();event("playing=false;draw()");
 }

 public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
 public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
 Uri u=r.getUrl();
 if(!"covers.invalid".equals(u.getHost()))return null;
 try{
 long id=Long.parseLong(u.getLastPathSegment());
 if(!ids.contains(id))throw new IOException();
 Uri file=ContentUris.withAppendedId(base,id);
 android.graphics.Bitmap b=null;
 if(android.os.Build.VERSION.SDK_INT>=29)try{b=m.getContentResolver().loadThumbnail(file,new android.util.Size(480,480),null);}catch(Exception ignored){}
 if(b==null){
 MediaMetadataRetriever mm=new MediaMetadataRetriever();
 try{mm.setDataSource(m,file);byte[] bytes=mm.getEmbeddedPicture();if(bytes!=null)return new WebResourceResponse("image/jpeg",null,new ByteArrayInputStream(bytes));}finally{mm.release();}
 }else{
 ByteArrayOutputStream out=new ByteArrayOutputStream();b.compress(android.graphics.Bitmap.CompressFormat.JPEG,85,out);
 return new WebResourceResponse("image/jpeg",null,new ByteArrayInputStream(out.toByteArray()));
 }
 }catch(Exception ignored){}
 return new WebResourceResponse("image/jpeg",null,null);
 }
 @JavascriptInterface public void pin(){
  m.runOnUiThread(()->{
   android.appwidget.AppWidgetManager a=android.appwidget.AppWidgetManager.getInstance(m);
   if(!a.isRequestPinAppWidgetSupported()||!a.requestPinAppWidget(new ComponentName(m,Widget.class),null,null))
    event("msg('Добавь виджет через меню рабочего стола')");
  });
 }
 @JavascriptInterface public String scan(){
 JSONArray list=new JSONArray();
 String[] cols={"_id","title","artist","album","album_id","duration","track","album_artist"};
 Cursor result;
 try{result=m.getContentResolver().query(base,cols,"is_music!=0",null,"album_id DESC,track ASC,title ASC");}
 catch(Exception unsupported){
 try{result=m.getContentResolver().query(base,Arrays.copyOf(cols,7),"is_music!=0",null,"album_id DESC,track ASC,title ASC");}catch(Exception unavailable){return "[]";}
 }
 try(Cursor c=result){
 while(c!=null&&c.moveToNext()){
 long id=c.getLong(0);ids.add(id);
 list.put(new JSONArray().put(id).put(c.getString(1)).put(c.getString(2)).put(c.getString(3)).put(c.getLong(4)).put(c.getLong(5)).put(c.getColumnCount()>7?c.getString(7):null));
 }
 }catch(Exception e){return "[]";}
 return list.toString();
 }
 void event(String s){m.w.evaluateJavascript(s,null);}
 void release(){ready=false;if(mp!=null){mp.release();mp=null;}}
 String title="",artist="";
 void close(){abandon();
  release();
  if(NowPlaying.owner==this){NowPlaying.owner=null;m.stopService(new Intent(m,NowPlaying.class));}
 }
 void refresh(){if(NowPlaying.instance!=null)NowPlaying.instance.refresh();}
 void fail(){close();want=false;event("failed()");}
 @JavascriptInterface public void start(long id,String name,String by){if(!ids.contains(id))return;m.runOnUiThread(()->{
 if(!focusMusic()){silence();return;} release();want=true;selected=id;length=0;title=name;artist=by;
 NowPlaying.owner=this;
 if(NowPlaying.instance==null)m.startForegroundService(new Intent(m,NowPlaying.class));else refresh();
 played=last=0;counted=false;
 try{
 MediaPlayer p=mp=new MediaPlayer();
 p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
 p.setDataSource(m,ContentUris.withAppendedId(base,id));
 p.setOnErrorListener((x,a,b)->{if(mp==x)fail();return true;});
 p.setOnPreparedListener(x->{if(mp==x){length=x.getDuration();ready=true;if(pendingSeek>0){int s=Math.min(pendingSeek,Math.max(0,length-500));x.seekTo(s);last=s;pendingSeek=0;}if(want)x.start();refresh();}});
 p.setOnCompletionListener(x->{if(mp==x){record(x.getDuration());ready=false;event("ended("+id+")");}});
 p.prepareAsync();
 }catch(Exception e){fail();}
 });}
 void record(int pos){
 int d=pos-last;last=pos;
 if(d>0&&d<=2500)played+=d;
 if(!counted&&length>0&&played>=Math.min(30000,length/2)){
 counted=true;event("credit("+selected+")");
 }
 }
 @JavascriptInterface public void seekOnStart(int ms){pendingSeek=Math.max(0,ms);}
 @JavascriptInterface public void saveState(long trackId,int posMs,int repeatMode,boolean shuffled,String queueJson){
  playback.edit().putLong("trackId",trackId).putInt("posMs",posMs).putInt("repeatMode",repeatMode).putBoolean("shuffled",shuffled).putString("queueJson",queueJson).apply();
 }
 @JavascriptInterface public String loadState(){
  if(!playback.contains("trackId"))return "";
  try{
   JSONObject o=new JSONObject();
   o.put("trackId",playback.getLong("trackId",-1));
   o.put("posMs",playback.getInt("posMs",0));
   o.put("repeatMode",playback.getInt("repeatMode",0));
   o.put("shuffled",playback.getBoolean("shuffled",false));
   o.put("queueJson",playback.getString("queueJson","[]"));
   return o.toString();
  }catch(Exception e){return "";}
 }
 @JavascriptInterface public void pause(boolean stop){m.runOnUiThread(()->{resumeOnGain=false;if(stop||!focusMusic()){silence();return;}want=true;if(ready)mp.start();refresh();});}
 @JavascriptInterface public void seek(int ms){m.runOnUiThread(()->{if(ready){last=ms;mp.seekTo(ms);h.postDelayed(this::refresh,250);}});}
 final Runnable poll=new Runnable(){public void run(){
 if(ready&&mp!=null&&mp.isPlaying()){int pos=mp.getCurrentPosition();if(pos/1000!=last/1000)Widget.progress(m,pos,length);record(pos);event("positionAt("+selected+","+pos+","+length+")");}
 h.postDelayed(this,750);
 }};
}


