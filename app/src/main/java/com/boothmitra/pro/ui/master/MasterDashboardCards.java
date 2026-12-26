package com.boothmitra.pro.ui.master;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import com.boothmitra.pro.R;
import java.util.function.BooleanSupplier;
/** Only rendering and guarded taps. Business callbacks stay in the shell. */
public final class MasterDashboardCards {
    private static final int BLUE=0xff153781;
    private final Activity activity;
    private final BooleanSupplier allowed;
    public MasterDashboardCards(Activity activity,BooleanSupplier allowed){this.activity=activity;this.allowed=allowed;}
    private int dp(int n){return Math.round(n*activity.getResources().getDisplayMetrics().density);}
    public void buildMasterBoxes(LinearLayout panel,Runnable[] actions){
        if(actions.length!=6)throw new IllegalArgumentException("Six master cards required");
        TextView heading=new TextView(activity);heading.setText("Master Admin • DEMO");heading.setTextSize(22);
        heading.setTypeface(null,Typeface.BOLD);heading.setTextColor(BLUE);heading.setPadding(0,dp(14),0,dp(10));panel.addView(heading);
        LinearLayout first=new LinearLayout(activity);first.setOrientation(LinearLayout.HORIZONTAL);panel.addView(first);
        masterBox(first,R.drawable.master_icon_candidate,"1  Candidate Management\nनाम • विधानसभा • पार्टी\nTeam • Permission • Design",actions[0]);
        masterBox(first,R.drawable.master_icon_data,"2  Data Management\nImport • Export\nBackup • Sync",actions[1]);
        LinearLayout second=new LinearLayout(activity);second.setOrientation(LinearLayout.HORIZONTAL);panel.addView(second);
        masterBox(second,R.drawable.master_icon_settings,"3  Settings\nभाषा • ऐप\nDefault design",actions[2]);
        masterBox(second,R.drawable.master_icon_ai,"4  AI Settings\nAI access\nRole permissions",actions[3]);
        LinearLayout third=new LinearLayout(activity);third.setOrientation(LinearLayout.HORIZONTAL);panel.addView(third);
        masterBox(third,R.drawable.master_icon_app_diagnostic,"5  App Diagnostic\nDB • Sync • Printer\nApp version",actions[4]);
        masterBox(third,R.drawable.master_icon_login_diagnostic,"6  Login Diagnostic\nEmail • Mobile • QR\nOTP • Phone lock",actions[5]);
    }
    private void masterBox(LinearLayout row,int icon,String title,Runnable action){
        Button box=new Button(activity);box.setAllCaps(false);box.setText(title);box.setTextColor(BLUE);box.setTextSize(14);
        box.setCompoundDrawablesWithIntrinsicBounds(0,icon,0,0);box.setCompoundDrawablePadding(dp(6));
        box.setBackgroundResource(R.drawable.login_card);box.setMinHeight(dp(152));box.setPadding(dp(9),dp(12),dp(9),dp(12));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-1,1f);params.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(box,params);
        box.setOnClickListener(v->{if(allowed.getAsBoolean())action.run();});
    }
}
