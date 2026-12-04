package ir.legiongames.voice;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity implements VoiceClient.Listener {
    private static final int REQ_MIC=71;
    private EditText tokenInput, roomInput;
    private TextView status, peers;
    private Button connect, mute, deafen, ptt;
    private VoiceClient client;
    private boolean connected=false, muted=false, deafened=false;
    private final int bg=Color.rgb(16,23,19), panel=Color.rgb(27,39,32), green=Color.rgb(35,180,105), orange=Color.rgb(242,140,40), white=Color.WHITE;

    @Override public void onCreate(Bundle b){super.onCreate(b); getWindow().setStatusBarColor(bg); getWindow().setNavigationBarColor(bg); buildUi();}
    private void buildUi(){
        LinearLayout page=new LinearLayout(this); page.setOrientation(1); page.setPadding(dp(22),dp(28),dp(22),dp(18)); page.setBackgroundColor(bg); page.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView logo=new TextView(this); logo.setText("L" ); logo.setTextColor(green); logo.setTextSize(42); logo.setTypeface(null,Typeface.BOLD); logo.setGravity(Gravity.CENTER); TextView brand=new TextView(this); brand.setText("LegionVoice"); brand.setTextColor(white); brand.setTextSize(27); brand.setTypeface(null,Typeface.BOLD); brand.setGravity(Gravity.CENTER);
        TextView sub=new TextView(this); sub.setText("ارتباط صوتی جامعه LegionGames"); sub.setTextColor(0xFFB8C8BE); sub.setTextSize(14); sub.setGravity(Gravity.CENTER);
        page.addView(logo); page.addView(brand); page.addView(sub); space(page,28);
        status=new TextView(this); status.setText("●  قطع اتصال"); status.setTextColor(orange); status.setTextSize(15); status.setGravity(Gravity.CENTER); status.setPadding(0,dp(14),0,dp(14)); status.setBackground(round(panel)); page.addView(status,match()); space(page,22);
        roomInput=field("شناسه اتاق (مثلاً lobby)"); page.addView(roomInput,match()); space(page,12);
        tokenInput=field("توکن ورود (JWT)"); tokenInput.setSingleLine(false); tokenInput.setMinLines(2); tokenInput.setInputType(129); page.addView(tokenInput,match()); space(page,16);
        connect=button("اتصال به اتاق",green); page.addView(connect,match()); connect.setOnClickListener(v->toggleConnect()); space(page,20);
        peers=new TextView(this); peers.setText("اعضای متصل: ۰"); peers.setTextColor(white); peers.setTextSize(15); peers.setGravity(Gravity.CENTER); peers.setPadding(0,dp(14),0,dp(14)); peers.setBackground(round(panel)); page.addView(peers,match()); space(page,18);
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER); mute=button("میکروفون",panel); deafen=button("ناشنوا",panel); row.addView(mute,new LinearLayout.LayoutParams(0,dp(52),1)); LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,dp(52),1); rp.leftMargin=dp(10); row.addView(deafen,rp); page.addView(row,match()); mute.setOnClickListener(v->setMuted(!muted)); deafen.setOnClickListener(v->setDeafened(!deafened)); space(page,14);
        ptt=button("برای صحبت نگه دار",orange); page.addView(ptt,match()); ptt.setOnTouchListener((v,e)->{if(!connected||client==null)return false; if(e.getAction()==MotionEvent.ACTION_DOWN){client.setPtt(true); return true;} if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL){client.setPtt(false); return true;} return true;});
        TextView footer=new TextView(this); footer.setText("voice.LegionGames.ir"); footer.setTextColor(0xFF82958A); footer.setTextSize(12); footer.setGravity(Gravity.CENTER); LinearLayout.LayoutParams fp=match(); fp.topMargin=dp(24); page.addView(footer,fp);
        setContentView(page); updateControls();
    }
    private EditText field(String hint){EditText e=new EditText(this); e.setHint(hint); e.setHintTextColor(0xFF82958A); e.setTextColor(white); e.setTextSize(14); e.setPadding(dp(15),dp(10),dp(15),dp(10)); e.setBackground(round(panel)); return e;}
    private Button button(String text,int color){Button b=new Button(this); b.setText(text); b.setTextColor(white); b.setAllCaps(false); b.setTextSize(14); b.setBackground(round(color)); return b;}
    private android.graphics.drawable.GradientDrawable round(int color){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(14)); return d;}
    private LinearLayout.LayoutParams match(){return new LinearLayout.LayoutParams(-1,dp(54));} private void space(LinearLayout l,int h){View v=new View(this); l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));} private int dp(int x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    private void toggleConnect(){if(connected){if(client!=null)client.disconnect(); connected=false; updateControls(); return;} String token=tokenInput.getText().toString().trim(), room=roomInput.getText().toString().trim(); if(token.isEmpty()){tokenInput.setError("توکن JWT الزامی است");return;} if(!room.matches("[A-Za-z0-9_-]{1,48}")){roomInput.setError("شناسه اتاق معتبر نیست");return;} if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.RECORD_AUDIO},REQ_MIC);return;} client=new VoiceClient(this, this); client.connect(BuildConfig.VOICE_WS_URL,token,room); status.setText("●  در حال اتصال..."); status.setTextColor(orange); connect.setEnabled(false); }
    private void setMuted(boolean value){muted=value;if(client!=null)client.setMuted(value); updateControls();}
    private void setDeafened(boolean value){deafened=value;if(client!=null)client.setDeafened(value); updateControls();}
    private void updateControls(){if(mute!=null){mute.setText(muted?"روشن‌کردن میکروفون":"قطع میکروفون");deafen.setText(deafened?"فعال‌کردن صدا":"ناشنوا شدن");connect.setText(connected?"قطع اتصال":"اتصال به اتاق");connect.setEnabled(true);}}
    @Override public void onConnected(){runOnUiThread(()->{connected=true;status.setText("●  متصل به اتاق");status.setTextColor(green);updateControls();});}
    @Override public void onDisconnected(String why){runOnUiThread(()->{connected=false;status.setText("●  قطع اتصال: "+why);status.setTextColor(orange);updateControls();});}
    @Override public void onPeerCount(int n){runOnUiThread(()->peers.setText("اعضای متصل: "+n));}
    @Override public void onError(String message){runOnUiThread(()->Toast.makeText(this,message,Toast.LENGTH_LONG).show());}
    @Override public void onRequestPermissionsResult(int r,@NonNull String[] p,@NonNull int[] g){super.onRequestPermissionsResult(r,p,g);if(r==REQ_MIC&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)toggleConnect();else Toast.makeText(this,"برای تماس صوتی اجازه میکروفون لازم است",Toast.LENGTH_LONG).show();}
    @Override protected void onDestroy(){if(client!=null)client.close();super.onDestroy();}
}
