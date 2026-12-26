package com.boothmitra.pro;
import com.boothmitra.pro.workspace.LoginTheme;
import org.junit.Test;
import static org.junit.Assert.*;

/** Pure rules for the isolated entry UI. Does not authenticate, send messages or access Android devices. */
public class EntryUiRulesTest {
    @Test public void languageChoiceAndFallback(){
        assertEquals("LANGUAGE",EntryLanguage.destination(null));
        assertEquals("LANGUAGE",EntryLanguage.destination("invalid"));
        assertEquals("LOGIN",EntryLanguage.destination("hi"));
        assertEquals("LOGIN",EntryLanguage.destination("en"));
        assertEquals("hi",EntryLanguage.display(null));
    }
    @Test public void noMasterSecondSplash(){
        assertFalse(QrEntryPreviewRules.showSecondSplash("MASTER_ADMIN"));
        assertFalse(QrEntryPreviewRules.showSecondSplash(null));
        for(String role:new String[]{"ADMIN","CANDIDATE","MAIN_OPERATOR","OPERATOR","SUB_OPERATOR"})
            assertTrue(QrEntryPreviewRules.showSecondSplash(role));
        assertTrue(QrEntryPreviewRules.issuerPreview("ADMIN"));
        assertFalse(QrEntryPreviewRules.issuerPreview("OPERATOR"));
    }
    @Test public void deviceLockRoutingExhaustive(){
        int allowed=0;
        for(int n=0;n<256;n++){
            boolean demo=(n&1)!=0,live=(n&2)!=0,valid=(n&4)!=0,match=(n&8)!=0,opt=(n&16)!=0,
                bio=(n&32)!=0,pin=(n&64)!=0,changed=(n&128)!=0;
            boolean route=AutoUnlockPreviewRules.shouldOfferSystemPrompt(demo,live,valid,match,opt,bio,pin,changed);
            assertEquals(n==62||n==94||n==126,route);
            if(route)allowed++;
        }
        assertEquals(3,allowed);
    }
    @Test public void formErrorsAndOtpFormat(){
        assertEquals(LoginFormRules.Error.EMAIL_REQUIRED,LoginFormRules.validate(false,"","x"));
        assertEquals(LoginFormRules.Error.EMAIL_FORMAT,LoginFormRules.validate(false,"not-an-email","x"));
        assertEquals(LoginFormRules.Error.MOBILE_FORMAT,LoginFormRules.validate(true,"12345","x"));
        assertEquals(LoginFormRules.Error.PASSWORD_REQUIRED,LoginFormRules.validate(false,"demo@example.invalid",""));
        assertEquals(LoginFormRules.Error.NONE,LoginFormRules.validate(false,"demo@example.invalid","sample"));
        assertEquals(LoginFormRules.Error.CREDENTIALS_OR_ACCOUNT,LoginFormRules.rejectedCredentials());
        assertTrue(LoginFormRules.otpFormat("000000"));
        assertFalse(LoginFormRules.otpFormat("ABCDEF"));
        assertFalse(LoginFormRules.otpFormat("123"));
    }
    @Test public void demoEntryRouting(){
        assertEquals(ProWorkspace.Role.OPERATOR,DemoEntryRouter.choice(0));
        assertEquals(ProWorkspace.Role.MASTER_ADMIN,DemoEntryRouter.choice(3));
        assertEquals(ProWorkspace.Role.OPERATOR,DemoEntryRouter.parse("unknown"));
        assertFalse(DemoEntryRouter.secondSplash(ProWorkspace.Role.MASTER_ADMIN));
        for(ProWorkspace.Role r:new ProWorkspace.Role[]{ProWorkspace.Role.ADMIN,ProWorkspace.Role.CANDIDATE,ProWorkspace.Role.OPERATOR})
            assertTrue(DemoEntryRouter.secondSplash(r));
    }
    @Test public void themeAndContrast(){
        LoginTheme d=LoginTheme.defaults();
        assertEquals("#153781|#F4D575|#F1F5FC|#253653",d.encode());
        assertEquals(d.encode(),LoginTheme.decode(d.encode()).encode());
        try{new LoginTheme(0xffffffff,0xffffffff,0xffffffff,0xff000000);fail("Low contrast accepted");}
        catch(IllegalArgumentException expected){}
    }
}
