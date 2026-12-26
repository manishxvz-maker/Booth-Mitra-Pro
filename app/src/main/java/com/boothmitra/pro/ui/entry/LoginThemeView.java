package com.boothmitra.pro.ui.entry;

import com.boothmitra.pro.workspace.*;
import com.boothmitra.pro.*;

import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;
import com.boothmitra.pro.R;

/** Apply validated theme without altering disabled login inputs or DEMO warning. */
public final class LoginThemeView {
    private LoginThemeView(){}
    public static void apply(View root, LoginTheme t) {
        root.findViewById(R.id.login_root).setBackgroundColor(t.background);
        root.findViewById(R.id.login_brand_header).setBackgroundColor(t.primary);
        rounded(root.findViewById(R.id.login_brand_badge),t.secondary,18);
        text(root,R.id.login_brand_badge,t.primary);
        text(root,R.id.login_brand_title,t.secondary);
        text(root,R.id.login_brand_subtitle,t.secondary);
        for(int id:new int[]{R.id.login_welcome,R.id.login_intro,R.id.login_id_label,R.id.login_password_label,
                R.id.login_note,R.id.login_help,R.id.login_version,R.id.login_language,R.id.login_fingerprint_note,R.id.login_qr_preview,R.id.login_method_email,R.id.login_method_mobile,R.id.login_forgot})text(root,id,t.text);
        for(int id:new int[]{R.id.login_method_email,R.id.login_method_mobile}){
            android.widget.RadioButton option=root.findViewById(id);
            int[][] states={{android.R.attr.state_checked},{}};
            option.setTextColor(new android.content.res.ColorStateList(states,new int[]{t.secondary,t.text}));
            android.graphics.drawable.StateListDrawable bg=new android.graphics.drawable.StateListDrawable();
            GradientDrawable active=new GradientDrawable();
            active.setColor(t.primary);active.setCornerRadius(10*option.getResources().getDisplayMetrics().density);
            bg.addState(states[0],active);bg.addState(states[1],new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            option.setBackground(bg);
        }
        rounded(root.findViewById(R.id.login_demo),t.primary,12);
        text(root,R.id.login_demo,t.secondary);
    }
    private static void text(View root,int id,int color){((TextView)root.findViewById(id)).setTextColor(color);}
    private static void rounded(View v,int color,int radius) {
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius*v.getResources().getDisplayMetrics().density);
        v.setBackground(shape);
    }
}
