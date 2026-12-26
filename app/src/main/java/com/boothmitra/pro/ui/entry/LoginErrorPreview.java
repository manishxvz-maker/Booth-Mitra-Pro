package com.boothmitra.pro.ui.entry;

import com.boothmitra.pro.workspace.*;
import com.boothmitra.pro.*;
import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.TextView;
import com.boothmitra.pro.R;
import com.boothmitra.pro.LoginFormRules;

/** Local examples of validation failures. Never sends credentials or checks account existence. */
public final class LoginErrorPreview {
    private LoginErrorPreview(){}
    public static void clear(View root){
        for(int id:new int[]{R.id.login_identity_error,R.id.login_password_error,R.id.login_form_error}){
            TextView v=root.findViewById(id);v.setText("");v.setVisibility(View.GONE);
        }
    }
    public static void show(Activity a,View root){
        int[] labels={R.string.login_error_email_required,R.string.login_error_email_format,R.string.login_error_mobile_required,
            R.string.login_error_mobile_format,R.string.login_error_password_required,R.string.login_error_credentials,R.string.login_error_network};
        LoginFormRules.Error[] errors={LoginFormRules.Error.EMAIL_REQUIRED,LoginFormRules.Error.EMAIL_FORMAT,LoginFormRules.Error.MOBILE_REQUIRED,
            LoginFormRules.Error.MOBILE_FORMAT,LoginFormRules.Error.PASSWORD_REQUIRED,LoginFormRules.Error.CREDENTIALS_OR_ACCOUNT,LoginFormRules.Error.NETWORK};
        String[] options=new String[labels.length];
        for(int i=0;i<labels.length;i++)options[i]=a.getString(labels[i]);
        new AlertDialog.Builder(a).setTitle(R.string.login_error_demo_title)
            .setItems(options,(dialog,which)->apply(root,errors[which],labels[which]))
            .setNeutralButton(R.string.login_error_clear,(dialog,which)->clear(root)).setNegativeButton(R.string.login_ok_text,null).show();
    }
    private static void apply(View root,LoginFormRules.Error error,int message) {
        RadioGroup method=root.findViewById(R.id.login_method);
        if(error==LoginFormRules.Error.EMAIL_REQUIRED||error==LoginFormRules.Error.EMAIL_FORMAT)method.check(R.id.login_method_email);
        if(error==LoginFormRules.Error.MOBILE_REQUIRED||error==LoginFormRules.Error.MOBILE_FORMAT)method.check(R.id.login_method_mobile);
        clear(root);
        int id=error==LoginFormRules.Error.PASSWORD_REQUIRED?R.id.login_password_error:
               error==LoginFormRules.Error.CREDENTIALS_OR_ACCOUNT||error==LoginFormRules.Error.NETWORK?R.id.login_form_error:R.id.login_identity_error;
        TextView target=root.findViewById(id);target.setText(message);target.setVisibility(View.VISIBLE);
    }
}
