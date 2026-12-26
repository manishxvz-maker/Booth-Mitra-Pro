package com.boothmitra.pro.ui.common;
import android.app.Activity;
import android.graphics.Typeface;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.BooleanSupplier;
import com.boothmitra.pro.R;
/** Shared full-screen card menu. Guard checked at open and again on each tap. */
public final class CardMenuUi {
    private static final int BLUE=0xff153781,GOLD=0xffF4D575;
    private final Activity activity;
    private final BooleanSupplier allowed;
    public CardMenuUi(Activity activity,BooleanSupplier allowed){this.activity=activity;this.allowed=allowed;}
    private int dp(int n){return Math.round(n*activity.getResources().getDisplayMetrics().density);}
    /** Card-style submenu; existing actions stay in their original checked callbacks. */
    public void show(String title,String[] choices,int[] icons,java.util.function.IntConsumer select){
        if(!allowed.getAsBoolean()||icons.length!=choices.length)return;
        android.app.Dialog menu=new android.app.Dialog(activity);
        ScrollView scroll=new ScrollView(activity);scroll.setFillViewport(true);
        LinearLayout content=new LinearLayout(activity);content.setOrientation(LinearLayout.VERTICAL);
        content.setBackgroundColor(0xffF1F5FC);content.setPadding(dp(18),dp(18),dp(18),dp(18));scroll.addView(content);
        TextView banner=new TextView(activity);banner.setText("Booth Mitra Pro");
        banner.setTextColor(GOLD);banner.setBackgroundColor(BLUE);banner.setTypeface(null,Typeface.BOLD);
        banner.setGravity(android.view.Gravity.CENTER);banner.setTextSize(22);banner.setPadding(dp(10),dp(18),dp(10),dp(18));content.addView(banner);
        TextView heading=new TextView(activity);heading.setText(title+" • DEMO");heading.setTextColor(BLUE);heading.setTypeface(null,Typeface.BOLD);
        heading.setTextSize(22);heading.setPadding(0,dp(14),0,dp(8));content.addView(heading);
        for(int j=0;j<choices.length;j++){
            final int idx=j;Button item=new Button(activity);item.setText(choices[j]);item.setAllCaps(false);item.setTextColor(BLUE);
            item.setTextSize(15);item.setGravity(android.view.Gravity.START|android.view.Gravity.CENTER_VERTICAL);
            item.setCompoundDrawablesWithIntrinsicBounds(icons[j],0,0,0);item.setCompoundDrawablePadding(dp(12));item.setBackgroundResource(R.drawable.login_card);
            item.setPadding(dp(14),dp(10),dp(12),dp(10));item.setMinHeight(dp(76));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(10);content.addView(item,p);
            item.setOnClickListener(v->{menu.dismiss();if(allowed.getAsBoolean())select.accept(idx);});
        }
        Button close=new Button(activity);close.setText("वापस");close.setTextColor(BLUE);close.setAllCaps(false);
        close.setBackgroundResource(R.drawable.login_card);close.setOnClickListener(v->menu.dismiss());
        LinearLayout.LayoutParams closeParams=new LinearLayout.LayoutParams(-1,dp(50));closeParams.topMargin=dp(16);content.addView(close,closeParams);
        menu.setContentView(scroll);menu.show();
        if(menu.getWindow()!=null)menu.getWindow().setLayout(-1,-1);
    }
}
