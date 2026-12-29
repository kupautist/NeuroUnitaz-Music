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
 p.setOnPreparedListener(x->{if(mp==x){length=x.getDuration();ready=true;if(want)x.start();refresh();}});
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
 String pendingBackup="";
 @JavascriptInterface public void exportBackup(String json){
  pendingBackup=json==null?"":json;
  m.runOnUiThread(()->{
   Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"neuromusic-backup.json");
   try{m.startActivityForResult(i,85);}catch(Exception e){event("msg('Не удалось открыть выбор файла')");}
  });
 }
 @JavascriptInterface public void importBackup(){
  m.runOnUiThread(()->{
   Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
   try{m.startActivityForResult(i,86);}catch(Exception e){event("msg('Не удалось открыть выбор файла')");}
  });
 }
 void onExportUri(Uri uri){
  if(uri==null){pendingBackup="";return;}
  try(OutputStream os=m.getContentResolver().openOutputStream(uri)){
   if(os!=null)os.write(pendingBackup.getBytes("UTF-8"));
   event("msg('Бэкап сохранён')");
  }catch(Exception e){event("msg('Ошибка сохранения бэкапа')");}
  pendingBackup="";
 }
 void onImportUri(Uri uri){
  if(uri==null)return;
  try(InputStream is=m.getContentResolver().openInputStream(uri)){
   if(is==null)return;
   ByteArrayOutputStream buf=new ByteArrayOutputStream();
   byte[] b=new byte[4096];int n;
   while((n=is.read(b))!=-1)buf.write(b,0,n);
   String b64=android.util.Base64.encodeToString(buf.toByteArray(),android.util.Base64.NO_WRAP);
   event("if(typeof onBackupLoaded==='function')onBackupLoaded('"+b64+"')");
  }catch(Exception e){event("msg('Ошибка чтения бэкапа')");}
 }
 final android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
 final Runnable poll=new Runnable(){public void run(){
 if(ready&&mp!=null&&mp.isPlaying()){int pos=mp.getCurrentPosition();if(pos/1000!=last/1000)Widget.progress(m,pos,length);record(pos);event("positionAt("+selected+","+pos+","+length+")");}
 h.postDelayed(this,750);
 }};
}


