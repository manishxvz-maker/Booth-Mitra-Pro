package com.boothmitra.pro.ui.entry;

import com.boothmitra.pro.workspace.*;
import com.boothmitra.pro.*;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.text.InputType;
import com.boothmitra.pro.R;

/** Switches only the visible identity input in the demo. No credential capture or verification. */
public final class LoginIdentityPreview {
    private LoginIdentityPreview(){}
    public static void wire(View root) {
        RadioGroup mode=root.findViewById(R.id.login_method);
        TextView label=root.findViewById(R.id.login_id_label);
        EditText field=root.findViewById(R.id.login_id);
        mode.setOnCheckedChangeListener((group,id)-> {
            boolean mobile=id==R.id.login_method_mobile;
            LoginErrorPreview.clear(root);
            field.setText("");
            field.setInputType(mobile?InputType.TYPE_CLASS_PHONE:(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS));
            field.setEnabled(false);
            field.setSaveEnabled(false);
            label.setText(mobile?R.string.login_mobile_label:R.string.login_id_label_text);
            field.setHint(mobile?R.string.login_mobile_hint:R.string.login_id_hint);
        });
        mode.check(R.id.login_method_email);
    }
}
