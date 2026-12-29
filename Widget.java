package app.neurounitaz.demo;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.widget.RemoteViews;
public class Widget extends AppWidgetProvider {
 public void onUpdate(Context c,AppWidgetManager mgr,int[] ids){update(c);}
 public void onReceive(Context c,Intent intent){
  if("app.neurounitaz.demo.PLAY".equals(intent.getAction())){
   int d=intent.getIntExtra("direction",0);
   if(NowPlaying.owner!=null)NowPlaying.owner.event(d==0?"toggle()":"step("+Integer.signum(d)+")");
   else c.startActivity(new Intent(c,Main.class).setAction("WIDGET").putExtra("direction",d).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP));
  }else super.onReceive(c,intent);
 }
 static Bitmap backdrop(Bitmap art,boolean label){
  int w=800,h=label?424:380;
  Bitmap result=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  Canvas canvas=new Canvas(result);
  float scale=Math.max(w/(float)art.getWidth(),h/(float)art.getHeight());
  float x=(w-art.getWidth()*scale)/2,y=(h-art.getHeight()*scale)/2;
  Paint brush=new Paint(3);
  canvas.drawBitmap(art,null,new RectF(x,y,w-x,h-y),brush);
  if(label){
   brush.setColor(Color.WHITE);brush.setTextSize(32);brush.setTypeface(Typeface.DEFAULT_BOLD);
   brush.setShadowLayer(5,0,2,Color.BLACK);
   canvas.drawText("Нейроунитаз Music",100,75,brush);
  }else{
   brush.setShader(new LinearGradient(0,0,w,h,0xd8090b0e,0x7708090a,Shader.TileMode.CLAMP));
   canvas.drawRect(0,0,w,h,brush);
  }
  return result;
 }
 static CharSequence device(Context c){
  if(android.os.Build.VERSION.SDK_INT>=30)try{
   android.media.MediaRoute2Info r=android.media.MediaRouter2.getInstance(c).getSystemController().getSelectedRoutes().get(0);
   if(r.getType()==android.media.MediaRoute2Info.TYPE_BUILTIN_SPEAKER)return "Этот телефон";
   return r.getName();
  }catch(RuntimeException ignored){}
  return "Устройства";
 }
 static void progress(Context c,int pos,int len){
  AppWidgetManager mgr=AppWidgetManager.getInstance(c);
  int[] ids=mgr.getAppWidgetIds(new ComponentName(c,Widget.class));
  if(ids.length==0)return;
  RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_output);
  v.setTextViewText(R.id.route,device(c));
  v.setProgressBar(R.id.progress,1000,(int)(1000L*pos/Math.max(1,len)),false);
  mgr.partiallyUpdateAppWidget(ids,v);
 }
 static void update(Context c){
  AppWidgetManager mgr=AppWidgetManager.getInstance(c);
  ComponentName name=new ComponentName(c,Widget.class);
  if(mgr.getAppWidgetIds(name).length==0)return;
  RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_output);
  v.setTextViewText(R.id.route,device(c));
  Player p=NowPlaying.owner;
  SharedPreferences prefs=c.getSharedPreferences("widget",0);
  if(p==null&&prefs.contains("title")){
   v.setTextViewText(R.id.title,prefs.getString("title",""));
   v.setTextViewText(R.id.by,prefs.getString("artist",""));
   byte[] bytes=android.util.Base64.decode(prefs.getString("cover",""),0);
   if(bytes.length>0)v.setImageViewBitmap(R.id.art,backdrop(BitmapFactory.decodeByteArray(bytes,0,bytes.length),false));
  }
  if(p!=null){
   v.setTextViewText(R.id.title,p.title);v.setTextViewText(R.id.by,p.artist);
   if(p.want)v.setImageViewResource(R.id.control,android.R.drawable.ic_media_pause);
   Bitmap art=NowPlaying.instance==null?null:NowPlaying.instance.artwork;
   if(art!=null){
    Bitmap thumb=Bitmap.createScaledBitmap(art,384,384,true);
    v.setImageViewBitmap(R.id.art,backdrop(art,false));
    java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();
    thumb.compress(Bitmap.CompressFormat.JPEG,88,data);
    prefs.edit().putString("title",p.title).putString("artist",p.artist).putString("cover",android.util.Base64.encodeToString(data.toByteArray(),2)).apply();
   }
  }
  v.setOnClickPendingIntent(R.id.route,PendingIntent.getActivity(c,35,new Intent(c,Output.class),PendingIntent.FLAG_IMMUTABLE));
  v.setOnClickPendingIntent(R.id.panel,PendingIntent.getActivity(c,32,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE));
  for(int d=-1;d<=1;d++){
   int button=d==0?R.id.control:d<0?R.id.prev:R.id.next;
   int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
   v.setOnClickPendingIntent(button,p==null?PendingIntent.getActivity(c,40+d,new Intent(c,Main.class).setAction("WIDGET").putExtra("direction",d),flags):PendingIntent.getBroadcast(c,40+d,new Intent(c,Widget.class).setAction("app.neurounitaz.demo.PLAY").putExtra("direction",d),flags));
  }
  if(p!=null&&p.ready)v.setProgressBar(R.id.progress,1000,(int)(1000L*p.mp.getCurrentPosition()/Math.max(1,p.length)),false);
  mgr.updateAppWidget(name,v);
 }
}

