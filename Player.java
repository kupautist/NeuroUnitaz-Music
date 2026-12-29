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
 int played,last;
 boolean counted;
 final AudioManager audio;
 final AudioFocusRequest focus;
 boolean focused;
 final BroadcastReceiver unplug=new BroadcastReceiver(){
  public void onReceive(Context c,Intent intent){silence();}
 };
 Player(Main main){
  m=main;audio=m.getSystemService(AudioManager.class);
  focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
   .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
   .setOnAudioFocusChangeListener(change->{if(change<0)silence();}).build();
  IntentFilter f=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
  if(android.os.Build.VERSION.SDK_INT>=33)m.registerReceiver(unplug,f,Context.RECEIVER_EXPORTED);else m.registerReceiver(unplug,f);
 }
 public void onPageFinished(WebView view,String url){m.widgetCommand();}
 void detach(){m.unregisterReceiver(unplug);}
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
 void release(){
  ready=false;
  if(eq!=null){try{eq.release();}catch(Exception ignored){}eq=null;}
  if(loud!=null){try{loud.release();}catch(Exception ignored){}loud=null;}
  if(mp!=null){mp.release();mp=null;}
 }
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
 p.setOnPreparedListener(x->{if(mp==x){length=x.getDuration();ready=true;attachFx(x.getAudioSessionId());if(want)x.start();refresh();}});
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
 @JavascriptInterface public void pause(boolean stop){m.runOnUiThread(()->{if(stop||!focusMusic()){silence();return;}want=true;if(ready)mp.start();refresh();});}
 @JavascriptInterface public void seek(int ms){m.runOnUiThread(()->{if(ready){last=ms;mp.seekTo(ms);h.postDelayed(this::refresh,250);}});}
 android.media.audiofx.Equalizer eq;
 android.media.audiofx.LoudnessEnhancer loud;
 boolean eqEnabled,loudEnabled;
 int[] eqLevels;
 int loudGainMb=400,crossfadeSec=0;
 void attachFx(int sessionId){
  try{
   eq=new android.media.audiofx.Equalizer(0,sessionId);
   short bands=eq.getNumberOfBands();
   if(eqLevels==null||eqLevels.length!=bands){
    eqLevels=new int[bands];
    for(short i=0;i<bands;i++)eqLevels[i]=eq.getBandLevel(i);
   }else{
    for(short i=0;i<bands;i++)eq.setBandLevel(i,(short)eqLevels[i]);
   }
   eq.setEnabled(eqEnabled);
  }catch(Exception ignored){eq=null;}
  try{
   loud=new android.media.audiofx.LoudnessEnhancer(sessionId);
   loud.setTargetGain(loudGainMb);
   loud.setEnabled(loudEnabled);
  }catch(Exception ignored){loud=null;}
 }
 @JavascriptInterface public void setThemeColor(int color,boolean lightIcons){
  m.runOnUiThread(()->{
   m.getWindow().setStatusBarColor(color);
   android.view.View v=m.getWindow().getDecorView();
   int vis=v.getSystemUiVisibility();
   v.setSystemUiVisibility(lightIcons?(vis|8192):(vis&~8192));
  });
 }
 @JavascriptInterface public String getEq(){
  try{
   JSONObject o=new JSONObject();
   o.put("eqEnabled",eqEnabled);
   o.put("loudEnabled",loudEnabled);
   o.put("loudGainMb",loudGainMb);
   o.put("crossfadeSec",crossfadeSec);
   if(eq!=null){
    short bands=eq.getNumberOfBands();
    short[] range=eq.getBandLevelRange();
    o.put("supported",true);o.put("min",range[0]);o.put("max",range[1]);
    JSONArray freqs=new JSONArray(),lvls=new JSONArray();
    for(short i=0;i<bands;i++){freqs.put(eq.getCenterFreq(i)/1000);lvls.put(eqLevels!=null&&i<eqLevels.length?eqLevels[i]:eq.getBandLevel(i));}
    o.put("freqs",freqs);o.put("levels",lvls);
   }else o.put("supported",false);
   return o.toString();
  }catch(Exception e){return "{\"supported\":false}";}
 }
 @JavascriptInterface public void setEq(boolean enabled,String levelsJson){
  eqEnabled=enabled;
  try{
   JSONArray a=new JSONArray(levelsJson);
   eqLevels=new int[a.length()];
   for(int i=0;i<a.length();i++)eqLevels[i]=a.getInt(i);
  }catch(Exception ignored){}
  m.runOnUiThread(()->{
   if(eq!=null)try{
    if(eqLevels!=null)for(short i=0;i<Math.min(eqLevels.length,eq.getNumberOfBands());i++)eq.setBandLevel(i,(short)eqLevels[i]);
    eq.setEnabled(eqEnabled);
   }catch(Exception ignored){}
  });
 }
 @JavascriptInterface public void setLoudness(boolean enabled,int gainMb){
  loudEnabled=enabled;loudGainMb=gainMb;
  m.runOnUiThread(()->{
   if(loud!=null)try{loud.setTargetGain(gainMb);loud.setEnabled(enabled);}catch(Exception ignored){}
  });
 }
 @JavascriptInterface public void setCrossfade(int sec){crossfadeSec=Math.max(0,Math.min(8,sec));}
 @JavascriptInterface public String getLyrics(long id){
  if(!ids.contains(id))return "";
  Uri uri=ContentUris.withAppendedId(base,id);
  try(Cursor c=m.getContentResolver().query(uri,new String[]{"_data"},null,null,null)){
   if(c!=null&&c.moveToFirst()){
    String p=c.getString(0);
    if(p!=null){
     File lrc=new File(p.replaceAll("\\.[^.]+$",".lrc"));
     if(lrc.exists()&&lrc.canRead()){
      byte[] raw=java.nio.file.Files.readAllBytes(lrc.toPath());
      return new String(raw,"UTF-8").replaceAll("\\[\\d{1,2}:\\d{2}(?:\\.\\d{1,3})?\\]","").trim();
     }
    }
   }
  }catch(Exception ignored){}
  try(InputStream is=m.getContentResolver().openInputStream(uri)){
   if(is!=null){
    byte[] head=new byte[262144];
    int n=is.read(head);
    if(n>10&&head[0]=='I'&&head[1]=='D'&&head[2]=='3'){
     int ver=head[3]&0xFF;
     for(int i=10;i<n-12;i++){
      if(head[i]=='U'&&head[i+1]=='S'&&head[i+2]=='L'&&head[i+3]=='T'){
       int sz=ver>=4?((head[i+4]&0x7F)<<21)|((head[i+5]&0x7F)<<14)|((head[i+6]&0x7F)<<7)|(head[i+7]&0x7F):((head[i+4]&0xFF)<<24)|((head[i+5]&0xFF)<<16)|((head[i+6]&0xFF)<<8)|(head[i+7]&0xFF);
       if(sz>4&&i+10+sz<=n){
        int enc=head[i+10]&0xFF;
        String cs=enc==1||enc==2?"UTF-16":enc==3?"UTF-8":"ISO-8859-1";
        int start=i+14;
        while(start<i+10+sz&&head[start]!=0)start++;
        start+=(enc==1||enc==2)?2:1;
        if(start<i+10+sz)return new String(head,start,(i+10+sz)-start,cs).replace("\0","").trim();
       }
      }
     }
    }
   }
  }catch(Exception ignored){}
  return "";
 }
 final android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
 final Runnable poll=new Runnable(){public void run(){
 if(ready&&mp!=null&&mp.isPlaying()){
  int pos=mp.getCurrentPosition();
  if(crossfadeSec>0&&length>crossfadeSec*2000){
   float fade=crossfadeSec*1000f;
   float v=Math.min(1f,Math.min(pos/fade,(length-pos)/fade));
   mp.setVolume(Math.max(0.05f,v),Math.max(0.05f,v));
  }
  if(pos/1000!=last/1000)Widget.progress(m,pos,length);record(pos);event("positionAt("+selected+","+pos+","+length+")");
 }
 h.postDelayed(this,750);
 }};
}


