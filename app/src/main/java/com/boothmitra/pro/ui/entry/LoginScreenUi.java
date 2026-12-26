package com.boothmitra.pro.ui.entry;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.widget.TextView;
import com.boothmitra.pro.BuildConfig;
import com.boothmitra.pro.DemoBoundary;
import com.boothmitra.pro.R;
import com.boothmitra.pro.workspace.LoginThemeStore;

/** Common login presentation. Shell owns routing and lifecycle; no auth provider here. */
public final class LoginScreenUi {
    private LoginScreenUi(){}
    public static void show(Activity activity,Runnable demo,Runnable recovery,Runnable qr,Runnable language,Runnable otp){
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY,BuildConfig.LIVE_BACKEND_ENABLED);
        activity.setContentView(R.layout.activity_login);
        LoginThemeStore themes=new LoginThemeStore(activity.getSharedPreferences("pro_v17_design_fixture",Context.MODE_PRIVATE));
        LoginThemeView.apply(activity.findViewById(R.id.login_root),themes.global());
        LoginIdentityPreview.wire(activity.findViewById(R.id.login_root));
        TextView version=activity.findViewById(R.id.login_version);
        version.setText("v"+BuildConfig.VERSION_NAME+"  •  DEMO UI");
        activity.findViewById(R.id.login_demo).setOnClickListener(v->demo.run());
        activity.findViewById(R.id.login_forgot).setOnClickListener(v->recovery.run());
        activity.findViewById(R.id.login_qr_preview).setOnClickListener(v->qr.run());
        activity.findViewById(R.id.login_language).setOnClickListener(v->language.run());
        activity.findViewById(R.id.login_help).setOnClickListener(v->new AlertDialog.Builder(activity)
            .setTitle("Help & Support").setMessage(R.string.login_help_dialog_message)
            .setNeutralButton(R.string.login_error_demo_title,(d,w)->LoginErrorPreview.show(activity,activity.findViewById(R.id.login_root)))
            .setNegativeButton(R.string.login_otp_preview,(d,w)->otp.run())
            .setPositiveButton(R.string.login_ok_text,null).show());
    }
}
