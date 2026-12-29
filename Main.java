package app.neurounitaz.demo;
import android.webkit.*;
public class Main extends android.app.Activity {
 WebView w;
 ValueCallback<android.net.Uri[]> photo;
 protected void onActivityResult(int request,int result,android.content.Intent data){
  super.onActivityResult(request,result,data);
  if(request==82&&photo!=null){
   android.net.Uri uri=result==RESULT_OK&&data!=null?data.getData():null;
   photo.onReceiveValue(uri!=null&&"content".equals(uri.getScheme())?new android.net.Uri[]{uri}:null);
   photo=null;
  }
  if(request==85&&player!=null)player.onExportUri(result==RESULT_OK&&data!=null?data.getData():null);
  if(request==86&&player!=null)player.onImportUri(result==RESULT_OK&&data!=null?data.getData():null);
 }
 Player player;
 String perm=android.os.Build.VERSION.SDK_INT>=33?"android.permission.READ_MEDIA_AUDIO":"android.permission.READ_EXTERNAL_STORAGE";
 public void onRequestPermissionsResult(int code,String[] names,int[] results){super.onRequestPermissionsResult(code,names,results);load();}
 void load(){w.loadUrl("file:///android_asset/index.html");}
 public void onDestroy(){player.h.removeCallbacks(player.poll);player.close();player.detach();w.destroy();super.onDestroy();}
 public void onCreate(android.os.Bundle b){
 super.onCreate(b);
 getWindow().setStatusBarColor(0xfff6f5f2);
 getWindow().getDecorView().setSystemUiVisibility(8192);
 w=new WebView(this);
 w.getSettings().setJavaScriptEnabled(true);
 w.getSettings().setDomStorageEnabled(true);
 w.setWebViewClient(new WebViewClient(){public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}});
 w.setWebChromeClient(new WebChromeClient(){
  public boolean onShowFileChooser(WebView view,ValueCallback<android.net.Uri[]> cb,FileChooserParams params){
   if(photo!=null)photo.onReceiveValue(null);
   photo=cb;
   android.content.Intent pick=new android.content.Intent(android.os.Build.VERSION.SDK_INT>=33?"android.provider.action.PICK_IMAGES":android.content.Intent.ACTION_OPEN_DOCUMENT);
   pick.setType("image/*");
   try{startActivityForResult(pick,82);}
   catch(android.content.ActivityNotFoundException ex){startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).setType("image/*"),82);}
   return true;
  }
 });
 setContentView(w);
 player=new Player(this);
 w.setWebViewClient(player);
 w.addJavascriptInterface(player,"AudioLibrary");
 player.h.post(player.poll);
 if(checkSelfPermission(perm)==0)load();else requestPermissions(new String[]{perm},1);
 }
 public void onNewIntent(android.content.Intent intent){super.onNewIntent(intent);setIntent(intent);widgetCommand();}
 void widgetCommand(){if("WIDGET".equals(getIntent().getAction())){getIntent().setAction(null);int d=Integer.signum(getIntent().getIntExtra("direction",0));player.event(d==0?"if(live)toggle()":"if(live)step("+d+")");}}
 public void onBackPressed(){w.evaluateJavascript("backDemo()",new ValueCallback<String>(){public void onReceiveValue(String s){if(!"true".equals(s)) moveTaskToBack(true);}});}
}

