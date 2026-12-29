package app.neurounitaz.demo;
import android.app.*;
import android.graphics.*;
import android.net.Uri;
import java.util.concurrent.*;
import android.content.*;
import android.os.*;
import android.media.*;
import android.media.session.*;
public class NowPlaying extends Service {
 static Player owner;
 static NowPlaying instance;
 MediaSession session;
 String last="";
 long artId=-1;
 Bitmap artwork;
 final ExecutorService loader=Executors.newSingleThreadExecutor();
 Bitmap load(long id){
  Uri uri=ContentUris.withAppendedId(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,id);
  try{
   if(Build.VERSION.SDK_INT>=29)return getContentResolver().loadThumbnail(uri,new android.util.Size(512,512),null);
  }catch(Exception ignored){}
  MediaMetadataRetriever r=new MediaMetadataRetriever();
  try{
   r.setDataSource(this,uri);
   byte[] b=r.getEmbeddedPicture();
   if(b!=null){
    BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
    BitmapFactory.decodeByteArray(b,0,b.length,o);o.inJustDecodeBounds=false;
    while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>768)o.inSampleSize*=2;
    return BitmapFactory.decodeByteArray(b,0,b.length,o);
   }
  }catch(Exception ignored){}finally{try{r.release();}catch(Exception ignored){}}
  return null;
 }
 void fetch(long id){
  artId=id;
  artwork=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888);
  android.graphics.drawable.Drawable logo=getApplicationInfo().loadIcon(getPackageManager());
  logo.setBounds(0,0,256,256);logo.draw(new Canvas(artwork));
  loader.execute(()->{
   Bitmap result=load(id);
   new Handler(Looper.getMainLooper()).post(()->{
    if(instance==this&&artId==id&&result!=null){artwork=result;last="";refresh();}
   });
  });
 }
 public IBinder onBind(Intent i){return null;}
 public void onCreate(){
  super.onCreate();
  getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("music","Плеер",NotificationManager.IMPORTANCE_LOW));
  session=new MediaSession(this,"NeuroMusic");
  session.setCallback(new MediaSession.Callback(){
   public void onPlay(){send("if(!playing)toggle()");}
   public void onPause(){send("if(playing)toggle()");}
   public void onStop(){onPause();}
   public void onSkipToPrevious(){send("step(-1)");}
   public void onSkipToNext(){send("step(1)");}
   public void onSeekTo(long ms){if(owner!=null)owner.seek((int)ms);}
  });
  session.setActive(true);instance=this;
 }
 void send(String js){if(owner!=null)owner.event(js);}
 PendingIntent action(String s,int code){
  return PendingIntent.getService(this,code,new Intent(this,NowPlaying.class).setAction(s),PendingIntent.FLAG_IMMUTABLE);
 }
 public int onStartCommand(Intent i,int flags,int id){
  if(owner==null){stopSelf();return START_NOT_STICKY;}
  String a=i==null?null:i.getAction();
  if("prev".equals(a))send("step(-1)");
  if("next".equals(a))send("step(1)");
  if("toggle".equals(a))send("toggle()");
  refresh();
  return START_NOT_STICKY;
 }
 void refresh(){
  Player p=owner;if(p==null)return;
  if(p.selected!=artId)fetch(p.selected);
  boolean play=p.want;
  int pos=p.ready?p.mp.getCurrentPosition():0;
  session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SEEK_TO).setState(play?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED,pos,play?1f:0f).build());
  String key=p.selected+"-"+p.length+"-"+play;
  if(key.equals(last)){Widget.progress(this,pos,p.length);return;}
  last=key;
  String app=getApplicationInfo().loadLabel(getPackageManager()).toString();
  MediaMetadata.Builder meta=new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,p.title).putString(MediaMetadata.METADATA_KEY_ARTIST,p.artist).putLong(MediaMetadata.METADATA_KEY_DURATION,p.length);
  Bitmap banner=Widget.backdrop(artwork,true);meta.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART,banner).putBitmap(MediaMetadata.METADATA_KEY_ART,banner);
  session.setMetadata(meta.build());
  PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,Main.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE);
  session.setSessionActivity(open);
  Notification n=new Notification.Builder(this,"music").setSmallIcon(R.drawable.wave_icon).setSubText(app).setLargeIcon(banner).setContentTitle(p.title).setContentText(p.artist).setContentIntent(open).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(play)
    .addAction(android.R.drawable.ic_media_previous,"Назад",action("prev",1))
    .addAction(play?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,play?"Пауза":"Играть",action("toggle",2))
    .addAction(android.R.drawable.ic_media_next,"Дальше",action("next",3))
    .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2)).build();
  startForeground(61,n);Widget.update(this);
 }
 public void onDestroy(){instance=null;Widget.update(this);loader.shutdownNow();session.release();super.onDestroy();}
}

