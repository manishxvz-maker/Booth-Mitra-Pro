package com.boothmitra.pro.workspace;
public class TestLoginTheme {
    public static void main(String[] args) {
        LoginTheme d=LoginTheme.defaults();
        if(!d.encode().equals("#153781|#F4D575|#F1F5FC|#253653"))throw new AssertionError("defaults");
        if(!LoginTheme.decode(d.encode()).encode().equals(d.encode()))throw new AssertionError("round-trip");
        LoginTheme alternate=new LoginTheme(LoginTheme.parseColor("#075E63"),LoginTheme.parseColor("#D4F2EA"),
            LoginTheme.parseColor("#EDF9F5"),LoginTheme.parseColor("#19434B"));
        if(!LoginTheme.decode(alternate.encode()).encode().equals(alternate.encode()))throw new AssertionError("alternate");
        try {LoginTheme.parseColor("#A000");throw new AssertionError("short accepted");}catch(IllegalArgumentException ok){}
        try {LoginTheme.parseColor("#00000000");throw new AssertionError("transparent accepted");}catch(IllegalArgumentException ok){}
        try {new LoginTheme(0xffffffff,0xffffffff,0xffffffff,0xff000000);throw new AssertionError("header contrast");}catch(IllegalArgumentException ok){}
        try {new LoginTheme(d.primary,d.secondary,0xffffffff,0xffdddddd);throw new AssertionError("body contrast");}catch(IllegalArgumentException ok){}
        try {new LoginTheme(d.primary,d.secondary,0xff000000,0xff000000);throw new AssertionError("background contrast");}catch(IllegalArgumentException ok){}
        if(LoginTheme.contrast(0xff000000,0xffffffff)!=21.0)throw new AssertionError("contrast");
        System.out.println("PASS: nine login theme validation/contrast checks");
    }
}
