package com.boothmitra.pro;

/** Future client format validation; no account lookup, verification, or credential storage. */
public final class LoginFormRules {
    public enum Error { NONE, EMAIL_REQUIRED, EMAIL_FORMAT, MOBILE_REQUIRED, MOBILE_FORMAT, PASSWORD_REQUIRED, CREDENTIALS_OR_ACCOUNT, NETWORK }
    private LoginFormRules(){}
    public static Error validate(boolean mobile,String identity,String password) {
        String value=identity==null?"":identity.trim();
        if(value.isEmpty())return mobile?Error.MOBILE_REQUIRED:Error.EMAIL_REQUIRED;
        if(mobile&&!value.matches("[0-9]{10}"))return Error.MOBILE_FORMAT;
        if(!mobile&&(!value.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")||value.length()>254))return Error.EMAIL_FORMAT;
        if(password==null||password.isEmpty())return Error.PASSWORD_REQUIRED;
        return Error.NONE;
    }
    /** Identical public result for wrong password, unknown identifier, unverified/disabled user. */
    public static Error rejectedCredentials(){return Error.CREDENTIALS_OR_ACCOUNT;}
    public static boolean otpFormat(String code){return code!=null&&code.matches("[0-9]{6}");}
}
