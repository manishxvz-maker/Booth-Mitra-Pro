package com.boothmitra.pro.ui.common;
import android.app.Activity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.HorizontalScrollView;
import java.util.function.IntConsumer;
/** Shared existing non-master dashboard tabs. Role-specific screens can reuse this component. */
public final class DashboardTabsUi {
    public final LinearLayout groups;
    public final HorizontalScrollView strip;
    public final LinearLayout[] sections;
    public final Button[] tabs;
    private final Activity activity;
    private int dp(int v){return Math.round(v*activity.getResources().getDisplayMetrics().density);}
    public DashboardTabsUi(Activity activity,IntConsumer selected){
        this.activity=activity;
        groups=new LinearLayout(activity);groups.setOrientation(LinearLayout.VERTICAL);
        String[] tabLabels={"Search / Booth","Survey / Map","Print","Scan / OMR","Reports / Sync","Admin"};
        String[] tabDescriptions={"Search / Booth","Survey / Map","Print / Presets","Scan / OMR","Reports / Sync","Admin / Workspace"};
        sections=new LinearLayout[tabLabels.length];tabs=new Button[tabLabels.length];
        strip=new HorizontalScrollView(activity);strip.setHorizontalScrollBarEnabled(true);
        LinearLayout row=new LinearLayout(activity);row.setOrientation(LinearLayout.HORIZONTAL);strip.addView(row);
        for(int n=0;n<tabLabels.length;n++){
            final int target=n;tabs[n]=new Button(activity);tabs[n].setText(tabLabels[n]);
            tabs[n].setContentDescription(tabDescriptions[n]);tabs[n].setSingleLine(true);tabs[n].setAllCaps(false);tabs[n].setTextSize(13);
            tabs[n].setMinWidth(0);tabs[n].setMinimumWidth(0);tabs[n].setMinHeight(dp(48));tabs[n].setMinimumHeight(dp(48));
            tabs[n].setPadding(dp(12),dp(6),dp(12),dp(6));
            row.addView(tabs[n],new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,LinearLayout.LayoutParams.WRAP_CONTENT));
            tabs[n].setOnClickListener(v->selected.accept(target));
            sections[n]=new LinearLayout(activity);sections[n].setOrientation(LinearLayout.VERTICAL);groups.addView(sections[n]);
        }
    }
}
