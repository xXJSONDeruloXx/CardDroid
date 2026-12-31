package io.github.jsonderulo.carddroid;

import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Locale;

public class Player extends Activity {
    static final String URL_305="https://github.com/webOSArchive/webos-emulator/releases/download/3.0.5/webOS.3.0.5.676.Touchpad.ova";
    static final String HASH="8bd51ac2595aa4bc319ac7f5afa3615f821b4ac7d5a4f7c2c38b4dc6cf240e38";
    static final int MINT=0xff63e9cb, INK=0xff101a25;
    LinearLayout root;
    ImageView screen;
    TextView status;
    Session session;
    int generation;
    boolean busy;
    File file(String name) { return new File(getFilesDir(),name); }
    int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        root=new LinearLayout(this);
        root.setGravity(Gravity.CENTER);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(INK);
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                    i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        setContentView(root);
        menu("");
    }

    TextView label(String name,int size,int color){
        TextView v=new TextView(this);
        v.setText(name);
        v.setGravity(Gravity.CENTER);
        v.setTextSize(size);
        v.setTextColor(color);
        return v;
    }
    TextView button(String name,boolean main,Runnable click){
        TextView t=label(name,main?17:14,main?INK:Color.WHITE);
        GradientDrawable bg=new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(main?MINT:0xff213446);
        t.setBackground(bg);
        t.setOnClickListener(v->click.run());
        t.setFocusable(true);
        t.setOnFocusChangeListener((v,f)->bg.setStroke(dp(2),f?Color.WHITE:Color.TRANSPARENT));
        return t;
    }
    void menu(String message){
        generation++;
        if(session!=null) session.close();
        session=null;
        busy=false;
        root.setKeepScreenOn(false);
        root.removeAllViews();
        root.addView(label("CardDroid",36,Color.WHITE),-1,dp(60));
        root.addView(label("HP TouchPad    /    webOS 3.0.5",16,MINT),-1,dp(44));
        int width=Math.min(dp(350),getResources().getDisplayMetrics().widthPixels-dp(40));
        boolean ready=file("ready").exists();
        if(ready) root.addView(button("Start webOS",true,this::boot),width,dp(54));
        else {
            root.addView(button("Get appliance   ·   230 MB",true,()->new AlertDialog.Builder(this)
                .setTitle("Download webOS 3.0.5?")
                .setMessage("Download the TouchPad SDK appliance from webOS Archive on GitHub? Only proceed if you have permission to use this image. Allow 1.4 GB of free storage.")
                .setPositiveButton("Download",(d,i)->install(null)).setNegativeButton("Cancel",null).show()),width,dp(54));
            root.addView(new Space(this),1,dp(8));
            root.addView(button("Import local OVA",false,()->startActivityForResult(
                    new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),1)),width,dp(49));
        }
        status=label(message.isEmpty()?(ready?"Startup takes about two minutes. Tap the arrow in the dock to see apps.":"The tablet runs locally after setup."):message,14,0xffc4d0db);
        status.setPadding(0,dp(14),0,0);
        root.addView(status,width,-2);
    }

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result==RESULT_OK && data!=null && data.getData()!=null)install(data.getData());
    }
    void progress(String text){runOnUiThread(()->status.setText(text));}
    void install(Uri uri){
        if(busy)return;
        busy=true;
        root.removeAllViews();
        root.setKeepScreenOn(true);
        status=label("Preparing tablet…",19,MINT);
        root.addView(status,-1,-1);
        new Thread(()->{
            File ova=file("appliance"), vmdk=file("image.vmdk");
            HttpURLConnection conn=null;
            try{
                if(getFilesDir().getUsableSpace()<1400000000L)throw new IOException("Free 1.4 GB to install.");
                if(uri==null){
                    conn=(HttpURLConnection)new URL(URL_305).openConnection();
                    conn.setConnectTimeout(20000);
                    conn.setReadTimeout(45000);
                    if(conn.getResponseCode()!=200)throw new IOException("GitHub returned "+conn.getResponseCode());
                }
                MessageDigest digest=MessageDigest.getInstance("SHA-256");
                byte[] buf=new byte[131072];
                try(InputStream in=uri==null?conn.getInputStream():getContentResolver().openInputStream(uri);
                    OutputStream out=new FileOutputStream(ova)){
                    int n,total=0,last=-1;
                    while((n=in.read(buf))!=-1){
                        if(isDestroyed())throw new IOException("Cancelled");
                        if((total+=n)>230302720)throw new IOException("Wrong OVA size");
                        int percent=(int)(total*100L/230302720);
                        if(percent!=last){last=percent;progress("Reading webOS   ·   "+percent+"%");}
                        digest.update(buf,0,n);
                        out.write(buf,0,n);
                    }
                }
                StringBuilder sum=new StringBuilder();
                for(byte b:digest.digest())sum.append(String.format(Locale.ROOT,"%02x",b&255));
                if(!HASH.contentEquals(sum))throw new IOException("Choose the original webOS Archive 3.0.5.676 TouchPad OVA.");
                progress("Converting the virtual disk…");
                try(RandomAccessFile tar=new RandomAccessFile(ova,"r");
                    OutputStream disk=new FileOutputStream(vmdk);
                    OutputStream boot=new FileOutputStream(file("boot.iso"))){
                    // Fixed member offsets in the verified OVA.
                    tar.seek(11264);
                    for(int left=229628928;left>0;){
                        int n=Math.min(left,buf.length);
                        tar.readFully(buf,0,n);
                        disk.write(buf,0,n);
                        left-=n;
                    }
                    tar.seek(229640704);
                    byte[] iso=new byte[661504];
                    tar.readFully(iso);
                    // SeaVGABIOS mode 0x144 replaces the VirtualBox custom 1024x768x32 mode.
                    System.arraycopy("vga=836".getBytes("US-ASCII"),0,iso,233420,7);
                    System.arraycopy("vga=836".getBytes("US-ASCII"),0,iso,245717,7);
                    boot.write(iso);
                }
                ova.delete();
                Process p=new ProcessBuilder(getApplicationInfo().nativeLibraryDir+"/libconvert.so",
                    "convert","-f","vmdk","-O","raw","image.vmdk","disk")
                    .directory(getFilesDir()).redirectError(file("convert.log")).start();
                if(p.waitFor()!=0||file("disk").length()!=838926336L)throw new IOException("Disk conversion failed.");
                if(!file("ready").createNewFile())throw new IOException("Failed to save setup.");
                runOnUiThread(()->{busy=false;if(!isDestroyed())boot();});
            }catch(Exception e){runOnUiThread(()->menu("Setup failed. "+e.getMessage()));}
            finally{
                if(conn!=null)conn.disconnect();
                ova.delete();
                vmdk.delete();
            }
        }).start();
    }

    void boot(){
        int id=++generation;
        root.removeAllViews();
        root.setKeepScreenOn(true);
        screen=new ImageView(this);
        screen.setScaleType(ImageView.ScaleType.FIT_CENTER);
        screen.setBackgroundColor(Color.BLACK);
        root.addView(screen,new LinearLayout.LayoutParams(-1,0,1));
        screen.setOnTouchListener((v,e)->{
            if(session==null||screen.getDrawable()==null)return true;
            Matrix inv=new Matrix();
            screen.getImageMatrix().invert(inv);
            float[] pt={e.getX(),e.getY()};
            inv.mapPoints(pt);
            int a=e.getActionMasked();
            if(a<=3)session.touch((int)(pt[0]*32767/screen.getDrawable().getIntrinsicWidth()),
                    (int)(pt[1]*32767/screen.getDrawable().getIntrinsicHeight()),a==3?1:a);
            return true;
        });
        LinearLayout bar=new LinearLayout(this);
        root.addView(bar,-1,dp(54));
        String[] captions={"Back","Cards","Power","Stop"};
        String[] keys={"esc","home","end","stop"};
        for(int i=0;i<keys.length;i++){
            String key=keys[i];
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
            lp.setMargins(dp(3),dp(4),dp(3),dp(4));
            bar.addView(button(captions[i],false,()->{
                if(key.equals("stop"))new AlertDialog.Builder(this)
                    .setTitle("Power off the tablet?")
                    .setMessage("Unsaved changes may be lost.")
                    .setNegativeButton("Cancel",null)
                    .setPositiveButton("Stop",(d,which)->menu("")).show();
                else if(session!=null){session.key(key,true);session.key(key,false);}
            }),lp);
        }
        try{
            for(String name:getAssets().list("")){
                if(!name.endsWith(".bin"))continue;
                try(InputStream in=getAssets().open(name);OutputStream out=new FileOutputStream(file(name))){
                    byte[] buf=new byte[65536];
                    int n;
                    while((n=in.read(buf))!=-1)out.write(buf,0,n);
                }
            }
            session=new Session(getFilesDir(),getApplicationInfo().nativeLibraryDir,
                bitmap->runOnUiThread(()->{if(id==generation)screen.setImageBitmap(bitmap);}),
                reason->runOnUiThread(()->{if(id==generation)menu(reason);}));
        }catch(Exception e){menu(e.toString());}
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(session!=null && e.getAction()!=KeyEvent.ACTION_MULTIPLE){
            int code=e.getKeyCode();
            String key=null;
            if(code>=KeyEvent.KEYCODE_A&&code<=KeyEvent.KEYCODE_Z)
                key=String.valueOf((char)('a'+code-KeyEvent.KEYCODE_A));
            if(code>=KeyEvent.KEYCODE_0&&code<=KeyEvent.KEYCODE_9)
                key=String.valueOf((char)('0'+code-KeyEvent.KEYCODE_0));
            switch(code){
                case KeyEvent.KEYCODE_SPACE:key="spc";break;
                case KeyEvent.KEYCODE_ENTER:key="ret";break;
                case KeyEvent.KEYCODE_DEL:key="backspace";break;
                case KeyEvent.KEYCODE_DPAD_LEFT:key="left";break;
                case KeyEvent.KEYCODE_DPAD_RIGHT:key="right";break;
                case KeyEvent.KEYCODE_DPAD_UP:key="up";break;
                case KeyEvent.KEYCODE_DPAD_DOWN:key="down";break;
                case KeyEvent.KEYCODE_ESCAPE:key="esc";break;
                case KeyEvent.KEYCODE_SHIFT_LEFT:key="shift";break;
                case KeyEvent.KEYCODE_SHIFT_RIGHT:key="shift_r";break;
            }
            if(key!=null){
                if(e.getRepeatCount()==0)session.key(key,e.getAction()==KeyEvent.ACTION_DOWN);
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }
    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);
        if(!busy&&session==null)menu("");
    }
    @Override public void onBackPressed(){
        if(session!=null){session.key("esc",true);session.key("esc",false);}
        else if(!busy)super.onBackPressed();
    }
    @Override protected void onStop(){
        if(session!=null)session.send("stop");
        super.onStop();
    }
    @Override protected void onStart(){
        super.onStart();
        if(session!=null)session.send("cont");
    }
    @Override protected void onDestroy(){
        generation++;
        if(session!=null)session.close();
        super.onDestroy();
    }
}
