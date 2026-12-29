package app.neurounitaz.demo;
import android.app.Activity;
import android.content.Intent;
import android.media.MediaRouter2;
import android.os.Build;
import android.provider.Settings;

public class Output extends Activity {
 boolean requested;
 public void onWindowFocusChanged(boolean focused){
  super.onWindowFocusChanged(focused);
  if(!focused||requested)return;
  requested=true;
  boolean shown=false;
  try{
   if(Build.VERSION.SDK_INT>=34)shown=MediaRouter2.getInstance(this).showSystemOutputSwitcher();
  }catch(RuntimeException ignored){}
  if(!shown)startActivity(new Intent(Build.VERSION.SDK_INT>=29?Settings.Panel.ACTION_VOLUME:Settings.ACTION_BLUETOOTH_SETTINGS));
  finish();
  overridePendingTransition(0,0);
 }
}
