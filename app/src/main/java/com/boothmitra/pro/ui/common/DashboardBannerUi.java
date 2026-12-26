package com.boothmitra.pro.ui.common;
import android.app.Activity;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.boothmitra.pro.R;
import com.boothmitra.pro.workspace.WorkspaceDesign;
/** Neutral reusable dashboard banner; identity/branding selection is external. */
public final class DashboardBannerUi {
    private final Activity activity;
    public DashboardBannerUi(Activity activity){this.activity=activity;}
    private int dp(int n){return Math.round(n*activity.getResources().getDisplayMetrics().density);}
    public void add(LinearLayout root,WorkspaceDesign.Palette bannerPalette){
        // Top header banner: neutral art only. Image stays fit-centre (never cropped).
        android.widget.FrameLayout banner=new android.widget.FrameLayout(activity);

        banner.setBackgroundColor(bannerPalette.background);
        android.widget.ImageView bannerArt=new android.widget.ImageView(activity);
        bannerArt.setImageResource(R.drawable.dashboard_banner_art);
        bannerArt.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        bannerArt.setContentDescription("Booth Mitra Pro neutral demo banner");
        banner.addView(bannerArt,new android.widget.FrameLayout.LayoutParams(-1,-1));
        TextView title = new TextView(activity); title.setText("Booth Mitra Pro");title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setTextColor(bannerPalette.foreground);title.setTextSize(22);
        title.setTypeface(null, Typeface.BOLD);title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(dp(16),dp(8),dp(16),dp(8));
        banner.addView(title,new android.widget.FrameLayout.LayoutParams(-1,-1));
        root.addView(banner,new LinearLayout.LayoutParams(-1,dp(104)));
    }
}
