package com.boothmitra.pro.ui.entry;

import com.boothmitra.pro.*;
import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

/** OTP UI demonstration. No real OTP creation, SMS/email, account access, or session. */
public final class LoginOtpPreviewActivity extends Activity {
    public static final String RECOVERY_PREVIEW="recovery_preview";
    private boolean filled, verified, samplePasswords, loginExampleVerified, showingSecondSplash;
    private ProWorkspace.Role chosenDemoRole=ProWorkspace.Role.OPERATOR;
    private final android.os.Handler splashHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable completeDemo=()->{
        if(!isFinishing()&&!isDestroyed()&&showingSecondSplash&&loginExampleVerified&&!getIntent().getBooleanExtra(RECOVERY_PREVIEW,false)){
            finishDemoRole();
        }
    };
    @Override protected void attachBaseContext(Context base) {
        android.content.res.Configuration c=new android.content.res.Configuration(base.getResources().getConfiguration());
        c.setLocale(java.util.Locale.forLanguageTag(EntryLanguage.display(base.getSharedPreferences("pro_entry_preferences",MODE_PRIVATE).getString("language",""))));
        super.attachBaseContext(base.createConfigurationContext(c));
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY,BuildConfig.LIVE_BACKEND_ENABLED);
        boolean restoredRecovery=getIntent().getBooleanExtra(RECOVERY_PREVIEW,false);
        loginExampleVerified=state!=null && !restoredRecovery && state.getBoolean("login_example_verified",false);
        if(loginExampleVerified && state.getBoolean("second_splash_demo",false)){
            chosenDemoRole=DemoEntryRouter.parse(state.getString("explicit_demo_role"));
            showSecondSplash();return;
        }
        setContentView(R.layout.activity_otp_preview);
        boolean recovery=getIntent().getBooleanExtra(RECOVERY_PREVIEW,false);
        if(recovery){
            ((TextView)findViewById(R.id.otp_title)).setText(R.string.login_reset_title);
            ((TextView)findViewById(R.id.otp_desc)).setText(R.string.login_reset_desc);
        }
        View reset=findViewById(R.id.otp_reset_panel);
        EditText newPass=findViewById(R.id.reset_new_password), confirm=findViewById(R.id.reset_confirm_password);
        TextView resetMessage=findViewById(R.id.reset_message);
        EditText code=findViewById(R.id.otp_code);
        TextView message=findViewById(R.id.otp_message);
        filled=state!=null&&state.getBoolean("filled_demo");
        verified=recovery&&state!=null&&state.getBoolean("verified_demo")&&filled;
        reset.setVisibility(verified?View.VISIBLE:View.GONE);
        if(verified){
            hideOtpActions();message.setText(R.string.login_reset_verified);message.setTextColor(0xff17613B);message.setVisibility(View.VISIBLE);
        }
        if(filled)code.setText("000000");
        findViewById(R.id.otp_fill).setOnClickListener(v->{filled=true;verified=false;loginExampleVerified=false;findViewById(R.id.otp_continue_demo).setVisibility(View.GONE);samplePasswords=false;reset.setVisibility(View.GONE);newPass.setText("");confirm.setText("");code.setText("000000");message.setVisibility(View.GONE);});
        findViewById(R.id.otp_verify_demo).setOnClickListener(v->{
            boolean example=filled&&LoginFormRules.otpFormat(code.getText().toString())&&"000000".contentEquals(code.getText());
            verified=recovery&&example;
            loginExampleVerified=!recovery&&example;
            findViewById(R.id.otp_continue_demo).setVisibility(loginExampleVerified?View.VISIBLE:View.GONE);
            reset.setVisibility(verified?View.VISIBLE:View.GONE);
            if(verified)hideOtpActions();
            message.setText(example?(recovery?R.string.login_reset_verified:R.string.login_otp_verified):R.string.login_otp_required);
            message.setTextColor(example?0xff17613B:0xffA32222);message.setVisibility(View.VISIBLE);
        });
        if(loginExampleVerified)findViewById(R.id.otp_continue_demo).setVisibility(View.VISIBLE);
        findViewById(R.id.otp_continue_demo).setOnClickListener(v -> {
            if(!recovery&&loginExampleVerified)new android.app.AlertDialog.Builder(this)
                .setTitle("Choose demo role • no real identity")
                .setItems(DemoEntryRouter.labels(),(d,n)->{chosenDemoRole=DemoEntryRouter.choice(n);showSecondSplash();})
                .setNegativeButton("Cancel",null).show();
        });
        findViewById(R.id.reset_fill_demo).setOnClickListener(v->{
            if(!verified)return;
            samplePasswords=true;
            newPass.setText("DEMOONLY!");confirm.setText("DEMOONLY!");
            resetMessage.setVisibility(View.GONE);
        });
        findViewById(R.id.reset_save_demo).setOnClickListener(v->{
            if(!verified)return;
            boolean example=samplePasswords&&"DEMOONLY!".contentEquals(newPass.getText())&&"DEMOONLY!".contentEquals(confirm.getText());
            resetMessage.setText(example?R.string.login_reset_saved:R.string.login_reset_required);
            resetMessage.setTextColor(example?0xff17613B:0xffA32222);resetMessage.setVisibility(View.VISIBLE);
            if(example){newPass.setText("");confirm.setText("");samplePasswords=false;}
        });
        findViewById(R.id.otp_back).setOnClickListener(v->finish());
    }
    private void showSecondSplash(){
        // Explicitly chosen demo role, never a real identity or authorization.
        if(!loginExampleVerified || getIntent().getBooleanExtra(RECOVERY_PREVIEW,false))return;
        if(!DemoEntryRouter.secondSplash(chosenDemoRole)){finishDemoRole();return;}
        showingSecondSplash=true;
        setContentView(R.layout.activity_second_splash);
        ((TextView)findViewById(R.id.second_splash_role)).setText(DemoEntryRouter.label(chosenDemoRole)+" • Workspace DEMO");
        splashHandler.removeCallbacks(completeDemo);splashHandler.postDelayed(completeDemo,1200L);
    }
    private void finishDemoRole(){
        if(!loginExampleVerified||getIntent().getBooleanExtra(RECOVERY_PREVIEW,false)||isFinishing())return;
        android.content.Intent result=new android.content.Intent();
        result.putExtra(DemoEntryRouter.ROLE_RESULT,chosenDemoRole.name());setResult(RESULT_OK,result);finish();
    }
    @Override protected void onDestroy(){splashHandler.removeCallbacks(completeDemo);super.onDestroy();}
    private void hideOtpActions(){
        for(int id:new int[]{R.id.otp_fill,R.id.otp_verify_demo,R.id.otp_resend})findViewById(id).setVisibility(View.GONE);
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putBoolean("filled_demo",filled);state.putBoolean("verified_demo",verified);state.putBoolean("login_example_verified",loginExampleVerified);state.putBoolean("second_splash_demo",showingSecondSplash);state.putString("explicit_demo_role",chosenDemoRole.name());}
}
