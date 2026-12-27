package com.boothmitra.pro.ui.shell;

import com.boothmitra.pro.*;
import com.boothmitra.pro.ui.entry.LoginOtpPreviewActivity;
import com.boothmitra.pro.ui.entry.QrLoginUiPreviewActivity;
import com.boothmitra.pro.ui.shared.reports.CountingDayActivity;
import com.boothmitra.pro.ui.shared.print.PrinterTestActivity;
import com.boothmitra.pro.ui.shared.scan.ReviewScanActivity;

import android.app.Activity;
import com.boothmitra.pro.ui.VoterDetailPanel;
import com.boothmitra.pro.data.MultiSourceDataImporter;
import com.boothmitra.pro.data.VoterDatabaseHelper;
import android.app.AlertDialog;
import android.net.Uri;
import com.boothmitra.pro.scan.CentreQr;
import com.boothmitra.pro.ui.shared.map.FieldSurveyMapActivity;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;
import java.util.List;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.widget.Toast;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.EditText;
import android.text.TextWatcher;
import android.text.Editable;
import java.io.OutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainShellActivity extends Activity {
    private static final int BLUE = Color.rgb(21,55,129), GOLD = Color.rgb(244,213,117);
    private TextView status;
    private TextView dataBadge;
    private TextView catalogue;
    private VoterDetailPanel centrePanel;
    private Button moduleImport;
    private Button editPin;
    private Button photoButton;
    private Button mapButton;
    private Button facilityButton;
    private Button shareCentreButton;
    private Button printPresetButton;
    private android.content.SharedPreferences featurePrefs;
    private PrintPresets.Preset presetPending;
    private String presetKey;
    private ProWorkspace.Role presetRole;
    private String photoPickerKey;
    private ProWorkspace.Role photoPickerRole;
    private VoterDatabaseHelper database;
    private ProWorkspace.Centre selectedCentre;
    private ProWorkspace.Role role = ProWorkspace.Role.OPERATOR;
    private EditText search;
    private Button preview;
    private Button importFile;
    private Button exportFile;
    private ProWorkspace.Role pickerRole;
    private final DemoRoundReport report = DemoRoundReport.example();
    private static final int CREATE_PDF = 301, OPEN_CSV=302, CREATE_CSV=303, CREATE_REVIEW_PDF=304, OPEN_PHOTO=305, OPEN_MAP=306, CREATE_PUBLIC_PRESET=307, CREATE_BACKUP=308, CREATE_TURNOUT_PDF=309;
    private ProWorkspace.Role backupRole;
    private ProWorkspace.Role reportPickerRole, reviewPickerRole, turnoutPickerRole;
    private LinearLayout[] sections;
    private Button masterOfflineGuide;
    private final java.util.LinkedHashMap<String,Runnable> masterDataTools=new java.util.LinkedHashMap<>();
    private Button[] tabs;
    private static final int QR_ENTRY_PREVIEW=701, OTP_LOGIN_PREVIEW=702, MASTER_CANDIDATE_PREVIEW=703, MASTER_AI_PREVIEW=704;
    private static final String ENTRY_PREFS="pro_entry_preferences", LANGUAGE="language";
    private boolean splashShown, choosingLanguage;
    private ProWorkspace.Role pendingDemoRole;
    private final android.os.Handler entryHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable splashNext=() -> { if(!isFinishing() && !isDestroyed()) nextEntryScreen(); };
    private final Runnable demoSplashNext=() -> {
        if(!isFinishing()&&!isDestroyed()&&pendingDemoRole!=null){
            role=pendingDemoRole;pendingDemoRole=null;openDemo();
        }
    };
    @Override protected void attachBaseContext(android.content.Context base) {
        String chosen=base.getSharedPreferences(ENTRY_PREFS,MODE_PRIVATE).getString(LANGUAGE,"");
        android.content.res.Configuration c=new android.content.res.Configuration(base.getResources().getConfiguration());
        c.setLocale(java.util.Locale.forLanguageTag(EntryLanguage.display(chosen)));
        super.attachBaseContext(base.createConfigurationContext(c));
    }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY, BuildConfig.LIVE_BACKEND_ENABLED);
        splashShown=saved!=null && saved.getBoolean("entry_splash_shown",false);
        if (saved != null && saved.getBoolean("demo_acknowledged", false)) {
            role=DemoEntryRouter.parse(saved.getString("fixture_dashboard_role"));
            openDemo();
        } else if(saved!=null && saved.getString("pending_demo_role")!=null) {
            startDemoRole(DemoEntryRouter.parse(saved.getString("pending_demo_role")));
        } else if(saved!=null && saved.getBoolean("entry_choosing_language",false)) {
            showLanguageChooser();
        } else if(splashShown) {
            nextEntryScreen();
        } else {
            showFirstSplash();
        }
    }
    private String savedLanguage() { return getSharedPreferences(ENTRY_PREFS,MODE_PRIVATE).getString(LANGUAGE,""); }
    private void showFirstSplash() {
        splashShown=true;
        setContentView(R.layout.activity_first_splash);
        entryHandler.postDelayed(splashNext,1200L);
    }
    private void nextEntryScreen() {
        if ("LANGUAGE".equals(EntryLanguage.destination(savedLanguage()))) showLanguageChooser();
        else showLoginPreview();
    }
    private void showLanguageChooser() {
        choosingLanguage=true;
        setContentView(R.layout.activity_choose_language);
        findViewById(R.id.language_hindi).setOnClickListener(v -> selectLanguage("hi"));
        findViewById(R.id.language_english).setOnClickListener(v -> selectLanguage("en"));
        android.view.View back=findViewById(R.id.language_cancel);
        back.setVisibility(EntryLanguage.selected(savedLanguage())?android.view.View.VISIBLE:android.view.View.GONE);
        back.setOnClickListener(v -> showLoginPreview());
    }
    private void selectLanguage(String language) {
        if(!EntryLanguage.selected(language))return;
        if(!getSharedPreferences(ENTRY_PREFS,MODE_PRIVATE).edit().putString(LANGUAGE,language).commit()){
            Toast.makeText(this,R.string.login_language_error,Toast.LENGTH_LONG).show();return;
        }
        choosingLanguage=false;
        splashShown=true;
        recreate();
    }
    @Override protected void onDestroy() {
        entryHandler.removeCallbacks(splashNext);
        entryHandler.removeCallbacks(demoSplashNext);
        if(database!=null)database.close();
        super.onDestroy();
    }

    private void showLoginPreview() {
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY, BuildConfig.LIVE_BACKEND_ENABLED);
        choosingLanguage=false;
        com.boothmitra.pro.ui.entry.LoginScreenUi.show(this,
            this::chooseDemoRole,
            ()->{Intent i=new Intent(this,LoginOtpPreviewActivity.class);i.putExtra(LoginOtpPreviewActivity.RECOVERY_PREVIEW,true);startActivity(i);},
            ()->{Intent i=new Intent(this,QrLoginUiPreviewActivity.class);i.putExtra(QrLoginUiPreviewActivity.MODE,QrLoginUiPreviewActivity.ENTRY);startActivityForResult(i,QR_ENTRY_PREVIEW);},
            this::showLanguageChooser,
            ()->startActivityForResult(new Intent(this,LoginOtpPreviewActivity.class),OTP_LOGIN_PREVIEW));
    }
    private void chooseDemoRole(){
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY,BuildConfig.LIVE_BACKEND_ENABLED);
        new AlertDialog.Builder(this).setTitle("Choose demo role • वास्तविक Login नहीं")
            .setItems(DemoEntryRouter.labels(),(d,n)->startDemoRole(DemoEntryRouter.choice(n)))
            .setNegativeButton("रद्द",null).show();
    }
    private void startDemoRole(ProWorkspace.Role selected){
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY,BuildConfig.LIVE_BACKEND_ENABLED);
        if(demoAcknowledged||isFinishing())return;
        if(selected==null)selected=ProWorkspace.Role.OPERATOR;
        if(!DemoEntryRouter.secondSplash(selected)){
            pendingDemoRole=null;role=selected;openDemo();return;
        }
        pendingDemoRole=selected;
        setContentView(R.layout.activity_second_splash);
        ((TextView)findViewById(R.id.second_splash_role)).setText(DemoEntryRouter.label(selected)+" • Workspace DEMO");
        entryHandler.removeCallbacks(demoSplashNext);entryHandler.postDelayed(demoSplashNext,1200L);
    }

    @Override public void onBackPressed() {
        if (demoAcknowledged) {
            new AlertDialog.Builder(this)
                .setTitle("डेमो बंद करें?")
                .setMessage("आप लॉगिन पूर्वावलोकन पर लौटेंगे। डेमो डेटा नहीं मिटेगा।")
                .setNegativeButton("रद्द करें", null)
                .setPositiveButton("लॉगिन स्क्रीन", (d,w) -> {
                    Intent restart = new Intent(this, MainActivity.class);
                    finish();
                    startActivity(restart);
                }).show();
        } else if(pendingDemoRole!=null) {
            entryHandler.removeCallbacks(demoSplashNext);pendingDemoRole=null;showLoginPreview();
        } else if (choosingLanguage && EntryLanguage.selected(savedLanguage())) {
            showLoginPreview();
        } else {
            super.onBackPressed();
        }
    }
    private boolean demoAcknowledged;
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("demo_acknowledged", demoAcknowledged);
        if(demoAcknowledged)out.putString("fixture_dashboard_role",role.name());
        if(pendingDemoRole!=null)out.putString("pending_demo_role",pendingDemoRole.name());
        out.putBoolean("entry_splash_shown",splashShown);
        out.putBoolean("entry_choosing_language",choosingLanguage);
    }
    private void openDemo() {
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY,BuildConfig.LIVE_BACKEND_ENABLED);
        if (demoAcknowledged || isFinishing()) return;
        demoAcknowledged=true;
        database=new VoterDatabaseHelper(this);database.seedDemo();featurePrefs=getSharedPreferences("fixture_features",MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(20), dp(20), dp(20)); root.setBackgroundColor(Color.WHITE);
        com.boothmitra.pro.workspace.WorkspaceDesignStore branding =
            new com.boothmitra.pro.workspace.WorkspaceDesignStore(getSharedPreferences("pro_v17_design_fixture",MODE_PRIVATE));
        new com.boothmitra.pro.ui.common.DashboardBannerUi(this).add(root,branding.masterDesign().palette);
        dataBadge=new TextView(this);dataBadge.setTextSize(12);dataBadge.setTextColor(BLUE);
        dataBadge.setBackgroundColor(Color.rgb(238,242,251));dataBadge.setPadding(dp(8),dp(4),dp(8),dp(4));root.addView(dataBadge);
        TextView states=new TextView(this);states.setText("Sync: OFFLINE  •  Printer: not connected");
        states.setTextSize(12);states.setTextColor(Color.rgb(160,90,0));states.setContentDescription("Sync offline: server not configured. Printer not connected: test only.");root.addView(states);
        com.boothmitra.pro.ui.common.DashboardTabsUi tabsUi=new com.boothmitra.pro.ui.common.DashboardTabsUi(this,this::showSection);
        LinearLayout groups=tabsUi.groups;
        android.widget.HorizontalScrollView strip=tabsUi.strip;
        sections=tabsUi.sections;tabs=tabsUi.tabs;
        LinearLayout masterBoxes=new LinearLayout(this);masterBoxes.setOrientation(LinearLayout.VERTICAL);
        masterBoxes.setVisibility(android.view.View.GONE);
        root.addView(strip);root.addView(groups);root.addView(masterBoxes);
        Button a = new Button(this); a.setText("विधानसभा A — Part 1"); a.setOnClickListener(v -> show(ConstituencyDemo.SEGMENT_A)); sections[0].addView(a);
        Button b = new Button(this); b.setText("विधानसभा B — Part 1"); b.setOnClickListener(v -> show(ConstituencyDemo.SEGMENT_B)); sections[0].addView(b);
        status = new TextView(this); status.setTextSize(13); status.setPadding(0,dp(4),0,dp(4)); root.addView(status,root.indexOfChild(strip));
        TextView roleLabel = new TextView(this); roleLabel.setText("डेमो भूमिका • वास्तविक login नहीं");roleLabel.setTextSize(12); root.addView(roleLabel,root.indexOfChild(strip));
        Spinner roles = new Spinner(this); roles.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Master Admin (demo)","Admin (demo)","Operator (demo)","Candidate (read only)"})); roles.setSelection(role.ordinal()); root.addView(roles,root.indexOfChild(strip));
        TextView adminTitle=new TextView(this);adminTitle.setText("Admin / Workspace");adminTitle.setTypeface(null,Typeface.BOLD);adminTitle.setTextSize(18);sections[5].addView(adminTitle);
        Button qrIssuePreview=new Button(this);qrIssuePreview.setText("Admin QR जारी करें — डेमो");sections[5].addView(qrIssuePreview);
        qrIssuePreview.setOnClickListener(v->{
            if(!QrEntryPreviewRules.issuerPreview(role.name())){Toast.makeText(this,"Admin demo only",Toast.LENGTH_SHORT).show();return;}
            Intent i=new Intent(this,QrLoginUiPreviewActivity.class);i.putExtra(QrLoginUiPreviewActivity.MODE,QrLoginUiPreviewActivity.ISSUER);
            i.putExtra(QrLoginUiPreviewActivity.ROLE,role.name());startActivity(i);
        });
        Button operatorProfilePreview=new Button(this);operatorProfilePreview.setText("Main Operator Profile / QR — डेमो");sections[5].addView(operatorProfilePreview);
        operatorProfilePreview.setOnClickListener(v->{
            if(!QrEntryPreviewRules.profilePreview(role.name())){Toast.makeText(this,"Operator demo only",Toast.LENGTH_SHORT).show();return;}
            Intent i=new Intent(this,QrLoginUiPreviewActivity.class);i.putExtra(QrLoginUiPreviewActivity.MODE,QrLoginUiPreviewActivity.PROFILE);
            i.putExtra(QrLoginUiPreviewActivity.ROLE,role.name());startActivity(i);
        });
        Button candidateManageTeam=new Button(this);candidateManageTeam.setText("Candidate Team Management — demo");candidateManageTeam.setVisibility(android.view.View.GONE);sections[5].addView(candidateManageTeam);
        candidateManageTeam.setOnClickListener(v->{
            if(role!=ProWorkspace.Role.CANDIDATE){Toast.makeText(this,"Candidate demo only",Toast.LENGTH_SHORT).show();return;}
            Intent i=new Intent(this,com.boothmitra.pro.ui.candidate.CandidateTeamManagementPreviewActivity.class);
            i.putExtra(com.boothmitra.pro.ui.candidate.CandidateTeamManagementPreviewActivity.ROLE,role.name());startActivity(i);
        });
        Button config=new Button(this);config.setText("डेमो feature permissions");sections[5].addView(config);config.setOnClickListener(v->configureFeatures());
        Button workspacePreview=new Button(this);workspacePreview.setText("Candidate Workspace / Design (डेमो)");sections[5].addView(workspacePreview);
        workspacePreview.setOnClickListener(v->{
            if(role!=ProWorkspace.Role.MASTER_ADMIN && role!=ProWorkspace.Role.CANDIDATE){
                Toast.makeText(this,"Master Admin या Candidate की डेमो भूमिका चुनें",Toast.LENGTH_SHORT).show();return;
            }
            Intent i=new Intent(this,com.boothmitra.pro.ui.workspace.WorkspacePreviewActivity.class);
            i.putExtra("fixture_role",role.name());startActivity(i);
        });
        search = new EditText(this); search.setHint("केंद्र/भाग खोजें"); sections[0].addView(search);
        catalogue = new TextView(this); catalogue.setPadding(0,dp(12),0,dp(12)); sections[0].addView(catalogue);
        preview = new Button(this); preview.setText("नमूना CSV — पूर्वावलोकन (सेव नहीं)");
        preview.setOnClickListener(v -> {
            String csv=role==ProWorkspace.Role.ADMIN ? ProWorkspace.DEMO_CSV.substring(0,ProWorkspace.DEMO_CSV.lastIndexOf('\n')) : ProWorkspace.DEMO_CSV;
            try { catalogue.setText("पूर्वावलोकन: "+ProWorkspace.previewImport(role,csv).size()+" केंद्र; कोई डेटा सेव नहीं हुआ।"); }
            catch (RuntimeException ex) { catalogue.setText("पूर्वावलोकन अनुमति नहीं या अमान्य डेटा।"); }
        }); sections[0].addView(preview);
        importFile = new Button(this); importFile.setText("स्थानीय सार्वजनिक केंद्र CSV चुनें");
        importFile.setOnClickListener(v -> { pickerRole=role; Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("text/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,OPEN_CSV); });sections[0].addView(importFile);
        exportFile = new Button(this); exportFile.setText("अनुमत डेमो catalogue CSV export");
        exportFile.setOnClickListener(v -> { if(!feature(DemoFeatures.Feature.PDF_EXPORT))return;pickerRole=role; Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("text/csv");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"Pro-DEMO-centres.csv");startActivityForResult(i,CREATE_CSV); });sections[0].addView(exportFile);
        buildMasterBoxes(masterBoxes);
        Button masterWork=new Button(this);masterWork.setText("Survey • PDF • QR — केंद्र के काम");masterWork.setOnClickListener(v->showMasterDataTools());masterWork.setAllCaps(false);masterWork.setTextSize(15);masterWork.setTextColor(Color.WHITE);masterWork.setBackgroundResource(R.drawable.login_primary);masterWork.setBackgroundTintList(null);LinearLayout.LayoutParams workParams=new LinearLayout.LayoutParams(-1,dp(54));workParams.setMargins(dp(4),dp(8),dp(4),dp(4));masterBoxes.addView(masterWork,workParams);
        Button candidateHome=new Button(this);candidateHome.setText("Candidate Dashboard — डेमो");candidateHome.setVisibility(android.view.View.GONE);
        android.view.ViewGroup rolesParent=(android.view.ViewGroup)roles.getParent();rolesParent.addView(candidateHome,rolesParent.indexOfChild(roles)+1);
        candidateHome.setOnClickListener(v->{Intent i=new Intent(this,com.boothmitra.pro.ui.candidate.CandidateDashboardActivity.class);i.putExtra("fixture_role",role.name());startActivity(i);});
        roles.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> parent,android.view.View v,int position,long id){
                role=ProWorkspace.Role.values()[position];candidateHome.setVisibility(role==ProWorkspace.Role.CANDIDATE?android.view.View.VISIBLE:android.view.View.GONE);search.setText("");renderCatalogue();show(ConstituencyDemo.SEGMENT_A);refreshMapLabels();
                candidateManageTeam.setVisibility(role==ProWorkspace.Role.CANDIDATE?android.view.View.VISIBLE:android.view.View.GONE);
                boolean masterRole=role==ProWorkspace.Role.MASTER_ADMIN;
                masterBoxes.setVisibility(masterRole?android.view.View.VISIBLE:android.view.View.GONE);
                strip.setVisibility(masterRole?android.view.View.GONE:android.view.View.VISIBLE);
                groups.setVisibility(masterRole?android.view.View.GONE:android.view.View.VISIBLE);
                status.setVisibility(masterRole?android.view.View.GONE:android.view.View.VISIBLE);
            }
            public void onNothingSelected(AdapterView<?> parent){}
        });
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){renderCatalogue();}
            public void afterTextChanged(Editable e){}
        });
        renderCatalogue();
        TextView reportTitle = new TextView(this); reportTitle.setText("कुल गणना रिपोर्ट — काल्पनिक डेमो");
        reportTitle.setTextSize(18); reportTitle.setTypeface(null, Typeface.BOLD); sections[4].addView(reportTitle);
        TextView summary = new TextView(this); summary.setText(report.display()); sections[4].addView(summary);
        Button aggregateShare=new Button(this);aggregateShare.setText("काल्पनिक कुल रिपोर्ट शेयर करें");aggregateShare.setOnClickListener(v->{if(!feature(DemoFeatures.Feature.SHARE))return;
            Intent intent=new Intent(Intent.ACTION_SEND);intent.setType("text/plain");intent.putExtra(Intent.EXTRA_TEXT,"DEMO — कुल रिपोर्ट (आधिकारिक परिणाम नहीं)\n"+report.display()+"\n"+new java.util.Date());startActivity(Intent.createChooser(intent,"कुल रिपोर्ट शेयर"));
        });sections[4].addView(aggregateShare);

        Button printAggregate=new Button(this);printAggregate.setText("कुल A4 रिपोर्ट प्रिंट");printAggregate.setOnClickListener(v->{if(!feature(DemoFeatures.Feature.PRINT))return;try{AggregateA4Print.open(this,"Aggregate report",report.display());}catch(RuntimeException ex){Toast.makeText(this,"Android print सेवा उपलब्ध नहीं",Toast.LENGTH_LONG).show();}});sections[4].addView(printAggregate);
        Button savePdf = new Button(this); savePdf.setText("A4 डेमो रिपोर्ट PDF सेव करें");
        savePdf.setOnClickListener(v -> {if(!feature(DemoFeatures.Feature.PDF_EXPORT))return;
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.setType("application/pdf"); i.addCategory(Intent.CATEGORY_OPENABLE);
            i.putExtra(Intent.EXTRA_TITLE, "Booth-Mitra-Pro-DEMO.pdf");
            reportPickerRole=role;startActivityForResult(i, CREATE_PDF);
        }); sections[4].addView(savePdf);
        Button warroom=new Button(this);warroom.setText("War Room — Candidate / Admin (डेमो)");
        warroom.setOnClickListener(v->{if(!feature(DemoFeatures.Feature.TV_VIEW)||!com.boothmitra.pro.warroom.WarRoomDemo.allowed(role.name()))return;
            Intent i=new Intent(this,com.boothmitra.pro.ui.shared.warroom.WarRoomPreviewActivity.class);i.putExtra("fixture_role",role.name());startActivity(i);
        });sections[4].addView(warroom);
        Button turnoutPdf=new Button(this);turnoutPdf.setText("Voted / Pending — aggregate DEMO PDF");
        turnoutPdf.setOnClickListener(v->{
            if(!feature(DemoFeatures.Feature.PDF_EXPORT))return;
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/pdf");i.addCategory(Intent.CATEGORY_OPENABLE);
            i.putExtra(Intent.EXTRA_TITLE,"Pro-DEMO-Turnout-Totals.pdf");turnoutPickerRole=role;
            startActivityForResult(i,CREATE_TURNOUT_PDF);
        });sections[4].addView(turnoutPdf);
        Button reviewSheet = new Button(this); reviewSheet.setText("A4 दस्तावेज़ समीक्षा शीट (डेमो) ");
        reviewSheet.setOnClickListener(v -> {if(!feature(DemoFeatures.Feature.QA)||!feature(DemoFeatures.Feature.PDF_EXPORT))return;
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT); i.setType("application/pdf");
            i.addCategory(Intent.CATEGORY_OPENABLE); i.putExtra(Intent.EXTRA_TITLE,"Pro-DEMO-Document-Review.pdf");
            reviewPickerRole=role;startActivityForResult(i,CREATE_REVIEW_PDF);
        });sections[3].addView(reviewSheet);
        Button scanReview=new Button(this);scanReview.setText("📷 OMR दस्तावेज़ समीक्षा शीट स्कैन करें");scanReview.setOnClickListener(v->{if(feature(DemoFeatures.Feature.QA)){Intent scan=new Intent(this,ReviewScanActivity.class);scan.putExtra("fixture_role",role.name());startActivity(scan);}});sections[3].addView(scanReview);
        Button printer=new Button(this);printer.setText("Bluetooth ESC/POS — टेस्ट प्रिंट");printer.setOnClickListener(v->{if(feature(DemoFeatures.Feature.PRINT))startActivity(new Intent(this,PrinterTestActivity.class));});sections[2].addView(printer);
        Button help=new Button(this);masterOfflineGuide=help;help.setText("AI सहायता — ऑफलाइन गाइड");
        help.setOnClickListener(v->{if(!com.boothmitra.pro.workspace.MasterCandidateSettings.aiGuideAllowed(featurePrefs,role)){Toast.makeText(this,"Offline AI guide permission बंद है",Toast.LENGTH_SHORT).show();return;}new AlertDialog.Builder(this).setTitle("Booth Mitra Pro सहायता").setMessage("केंद्र QR: अधिकृत डेमो केंद्र चुनें।\nOMR: 200 QA slot PDF सेव करें, उसी का सीधा पूरा scan चुनें और समीक्षा करें।\nBluetooth: printer pair करके test करें।\nलाइव Gemini अभी कनेक्ट नहीं है।").setPositiveButton("ठीक",null).show();});sections[4].addView(help);
        android.view.View moduleActions=getLayoutInflater().inflate(R.layout.activity_main,root,false);
        TextView helpBanner=moduleActions.findViewById(R.id.tv_sos_banner);
        moduleActions.findViewById(R.id.btn_sos_raise).setOnClickListener(v -> {
            helpBanner.setText("स्थानीय सहायता बैनर — कोई SOS संदेश नहीं भेजा गया।");
            helpBanner.setVisibility(helpBanner.getVisibility()==android.view.View.VISIBLE?android.view.View.GONE:android.view.View.VISIBLE);
        });
        moduleActions.findViewById(R.id.btn_qr_scan).setOnClickListener(v -> scanCentre());
        mapButton=moduleActions.findViewById(R.id.btn_field_map);mapButton.setOnClickListener(v -> openMap());
        photoButton=moduleActions.findViewById(R.id.btn_centre_photo);photoButton.setOnClickListener(v -> selectCentrePhoto());
        moduleActions.findViewById(R.id.btn_live_report).setOnClickListener(v -> {if(feature(DemoFeatures.Feature.TV_VIEW))new AlertDialog.Builder(this).setTitle("काल्पनिक समेकित रिपोर्ट").setMessage(report.display()).setPositiveButton("ठीक",null).show();});
        moduleImport=moduleActions.findViewById(R.id.btn_import_local_cloud);
        moduleImport.setOnClickListener(v -> { if(ProWorkspace.canPreviewImport(role))importFile.performClick(); });
        moduleActions.findViewById(R.id.btn_counting_day).setOnClickListener(v -> {if(feature(DemoFeatures.Feature.TV_VIEW))startActivity(new Intent(this,CountingDayActivity.class));});
        moveAction(moduleActions,R.id.tv_sos_banner,4);
        moveAction(moduleActions,R.id.btn_sos_raise,4);
        moveAction(moduleActions,R.id.btn_qr_scan,3);
        moveAction(moduleActions,R.id.btn_live_report,4);
        moveAction(moduleActions,R.id.btn_import_local_cloud,0);
        moveAction(moduleActions,R.id.btn_field_map,1);
        moveAction(moduleActions,R.id.btn_centre_photo,1);
        moveAction(moduleActions,R.id.btn_counting_day,4);
        android.view.View panel=getLayoutInflater().inflate(R.layout.layout_voter_detail_panel,root,false);sections[0].addView(panel);
        centrePanel=new VoterDetailPanel(panel);
        editPin=new Button(this);editPin.setText("काल्पनिक केंद्र का manual pin");sections[1].addView(editPin);editPin.setOnClickListener(v -> editDemoPin());
        facilityButton=new Button(this);facilityButton.setText("सार्वजनिक केंद्र सुविधा सर्वे / इतिहास");sections[1].addView(facilityButton);facilityButton.setOnClickListener(v->openFacilitySurvey());
        shareCentreButton=new Button(this);shareCentreButton.setText("सार्वजनिक केंद्र जानकारी शेयर करें");sections[0].addView(shareCentreButton);shareCentreButton.setOnClickListener(v->shareCentre());
        printPresetButton=new Button(this);printPresetButton.setText("A4 Print Presets — सार्वजनिक सूचना / नमूना");sections[2].addView(printPresetButton);printPresetButton.setOnClickListener(v->choosePrintPreset());
        renderCatalogue();
        Button quick=new Button(this);quick.setText("Booth Agent / document counter — neutral demo");sections[0].addView(quick);quick.setOnClickListener(v->{
            List<ProWorkspace.Centre> items=database.visible(role,search.getText().toString());String[] labels=new String[items.size()];
            for(int n=0;n<labels.length;n++)labels[n]=items.get(n).display();
            if(labels.length==0){Toast.makeText(this,"कोई अनुमत केंद्र नहीं",Toast.LENGTH_SHORT).show();return;}
            ProWorkspace.Role opened=role;new AlertDialog.Builder(this).setTitle("Quick public-centre lookup").setItems(labels,(d,n)->{
                if(role!=opened)return;showCentre(items.get(n));if(selectedCentre==null)return;new AlertDialog.Builder(this).setTitle("केंद्र सहायक").setMessage(selectedCentre.display()+"\n"+"केवल सार्वजनिक सूचना/QA दस्तावेज़ (कोई व्यक्तिगत मतदाता रिकॉर्ड नहीं)").setNegativeButton("बंद",null).setNeutralButton("सार्वजनिक PDF",(choice,which)->choosePrintPreset()).setPositiveButton("QA दस्तावेज़",(choice,which)->{if(feature(DemoFeatures.Feature.QA)){Intent scan=new Intent(this,ReviewScanActivity.class);scan.putExtra("fixture_role",role.name());startActivity(scan);}}).show();
            }).show();
        });
        Button backupButton=new Button(this);backupButton.setText("Encrypted demo facility backup (JSON)");sections[4].addView(backupButton);backupButton.setOnClickListener(v->openBackupPicker());
        TextView syncBadge=new TextView(this);syncBadge.setText("● Sync: OFFLINE — server/OAuth अभी कॉन्फ़िगर नहीं; pending queue सुरक्षित");syncBadge.setTextColor(Color.rgb(160,90,0));sections[4].addView(syncBadge);
        TextView note = new TextView(this); note.setText("केंद्र QR, map, सुविधा सर्वे, QA OMR और Bluetooth test. स्थानीय डेमो भूमिका; Gemini/लाइव sync अभी जुड़े नहीं हैं।"); sections[4].addView(note);
        // Master-only shortcut registry for existing neutral data/document callbacks.
        masterDataTools.clear();
        masterDataTools.put("केंद्र चुनें / सार्वजनिक सूची",()->selectMasterCentre());
        masterDataTools.put("केंद्र QR lookup",()->scanCentre());
        masterDataTools.put("Map preview",()->openMap());
        masterDataTools.put("Manual centre pin",()->editDemoPin());
        masterDataTools.put("Public centre photo",()->selectCentrePhoto());
        masterDataTools.put("Centre facility survey / history",()->openFacilitySurvey());
        masterDataTools.put("Public centre information share",()->shareCentre());
        masterDataTools.put("Public A4 print presets",()->choosePrintPreset());
        masterDataTools.put("A4 QA review sheet",()->reviewSheet.performClick());
        masterDataTools.put("OMR document review scan",()->scanReview.performClick());
        masterDataTools.put("Aggregate report preview",()->showAggregatePreview());
        masterDataTools.put("Aggregate report share",()->aggregateShare.performClick());
        masterDataTools.put("Aggregate A4 print",()->printAggregate.performClick());
        masterDataTools.put("Aggregate PDF save",()->savePdf.performClick());
        masterDataTools.put("Aggregate Voted/Pending PDF (demo totals only)",()->turnoutPdf.performClick());
        masterDataTools.put("Counting day preview",()->{if(feature(DemoFeatures.Feature.TV_VIEW))startActivity(new Intent(this,CountingDayActivity.class));});
        boolean initialMaster=role==ProWorkspace.Role.MASTER_ADMIN;
        masterBoxes.setVisibility(initialMaster?android.view.View.VISIBLE:android.view.View.GONE);
        strip.setVisibility(initialMaster?android.view.View.GONE:android.view.View.VISIBLE);
        groups.setVisibility(initialMaster?android.view.View.GONE:android.view.View.VISIBLE);
        status.setVisibility(initialMaster?android.view.View.GONE:android.view.View.VISIBLE);
        candidateManageTeam.setVisibility(role==ProWorkspace.Role.CANDIDATE?android.view.View.VISIBLE:android.view.View.GONE);
        scroll.addView(root); setContentView(scroll); show(ConstituencyDemo.SEGMENT_A); refreshMapLabels(); showSection(0);
    }
    private void buildMasterBoxes(LinearLayout panel){
        new com.boothmitra.pro.ui.master.MasterDashboardCards(this,()->role==ProWorkspace.Role.MASTER_ADMIN)
            .buildMasterBoxes(panel,new Runnable[]{
                ()->openMasterPreview(com.boothmitra.pro.ui.master.MasterCandidatePreviewActivity.CANDIDATES),
                this::showMasterData,this::showMasterSettings,
                ()->openMasterPreview(com.boothmitra.pro.ui.master.MasterCandidatePreviewActivity.AI),
                ()->openMasterDiagnostic(com.boothmitra.pro.ui.master.MasterDiagnosticsPreviewActivity.APP),
                ()->openMasterDiagnostic(com.boothmitra.pro.ui.master.MasterDiagnosticsPreviewActivity.LOGIN)
            });
    }
    private void openMasterPreview(String mode){
        if(role!=ProWorkspace.Role.MASTER_ADMIN)return;
        Intent i=new Intent(this,com.boothmitra.pro.ui.master.MasterCandidatePreviewActivity.class);
        i.putExtra(com.boothmitra.pro.ui.master.MasterCandidatePreviewActivity.ROLE,role.name());
        i.putExtra(com.boothmitra.pro.ui.master.MasterCandidatePreviewActivity.MODE,mode);
        startActivityForResult(i,com.boothmitra.pro.ui.master.MasterCandidatePreviewActivity.CANDIDATES.equals(mode)?MASTER_CANDIDATE_PREVIEW:MASTER_AI_PREVIEW);
    }
    private void openMasterDiagnostic(String mode){
        if(role!=ProWorkspace.Role.MASTER_ADMIN)return;
        Intent i=new Intent(this,com.boothmitra.pro.ui.master.MasterDiagnosticsPreviewActivity.class);
        i.putExtra(com.boothmitra.pro.ui.master.MasterDiagnosticsPreviewActivity.ROLE,role.name());
        i.putExtra(com.boothmitra.pro.ui.master.MasterDiagnosticsPreviewActivity.MODE,mode);startActivity(i);
    }
    private void showMasterData(){
        if(role!=ProWorkspace.Role.MASTER_ADMIN)return;
        String[] options={"Local catalogue देखें","Sample CSV preview","Local public-centre CSV import","Catalogue CSV export",
            "Encrypted demo backup","Master catalogue revision refresh","Cloud/OAuth और Sync status","Public centre, QA और aggregate records"};
        showMasterCardMenu("Data Management",options,new int[]{R.drawable.master_icon_data,R.drawable.master_icon_info,R.drawable.master_icon_import,R.drawable.master_icon_export,R.drawable.master_icon_backup,R.drawable.master_icon_refresh,R.drawable.master_icon_cloud,R.drawable.master_icon_data},n->{
            if(role!=ProWorkspace.Role.MASTER_ADMIN)return;
            if(n==0){renderCatalogue();new AlertDialog.Builder(this).setTitle("Local catalogue").setMessage(catalogue.getText()).setPositiveButton("OK",null).show();}
            else if(n==1){preview.performClick();new AlertDialog.Builder(this).setTitle("Sample CSV preview").setMessage(catalogue.getText()).setPositiveButton("OK",null).show();}
            else if(n==2)importFile.performClick();
            else if(n==3)exportFile.performClick();
            else if(n==4)openBackupPicker();
            else if(n==5)new AlertDialog.Builder(this).setTitle("Master catalogue revision").setMessage("केवल local demo revision; मौजूदा DB/queue/data नहीं मिटेगा।")
                .setNegativeButton("रद्द",null).setPositiveButton("Refresh",(d,w)->{
                    if(role!=ProWorkspace.Role.MASTER_ADMIN)return;
                    com.boothmitra.pro.workspace.WorkspaceDesignStore design=new com.boothmitra.pro.workspace.WorkspaceDesignStore(getSharedPreferences("pro_v17_design_fixture",MODE_PRIVATE));
                    boolean ok=design.refreshCatalogue();Toast.makeText(this,ok?"Revision "+design.catalogue():"Refresh नहीं हुआ",Toast.LENGTH_SHORT).show();
                }).show();
            else if(n==6)new AlertDialog.Builder(this).setTitle("Cloud / Sync").setMessage("OFFLINE • OAuth / server अभी कॉन्फ़िगर नहीं। पुरानी queue सुरक्षित।").setPositiveButton("OK",null).show();
            else showMasterDataTools();
        });
    }
    private void showMasterDataTools(){
        if(role!=ProWorkspace.Role.MASTER_ADMIN)return;
        String[] options=masterDataTools.keySet().toArray(new String[0]);int[] icons=new int[options.length];
        java.util.Arrays.fill(icons,R.drawable.master_icon_data);
        showMasterCardMenu("Public centre & document tools",options,icons,n->{
            if(role!=ProWorkspace.Role.MASTER_ADMIN)return;
            Runnable action=masterDataTools.get(options[n]);if(action!=null)action.run();
        });
    }
    private void selectMasterCentre(){
        if(role!=ProWorkspace.Role.MASTER_ADMIN)return;
        List<ProWorkspace.Centre> choices=database.visible(role,"");
        if(choices.isEmpty()){Toast.makeText(this,"कोई अधिकृत केंद्र नहीं",Toast.LENGTH_SHORT).show();return;}
        String[] labels=new String[choices.size()];for(int n=0;n<labels.length;n++)labels[n]=choices.get(n).display();
        new AlertDialog.Builder(this).setTitle("Select public centre").setItems(labels,(dialog,n)->{
            if(role==ProWorkspace.Role.MASTER_ADMIN){showCentre(choices.get(n));Toast.makeText(this,"केंद्र चुना: "+choices.get(n).part,Toast.LENGTH_SHORT).show();}
        }).setNegativeButton("रद्द",null).show();
    }
    private void showAggregatePreview(){
        if(role==ProWorkspace.Role.MASTER_ADMIN&&feature(DemoFeatures.Feature.TV_VIEW))new AlertDialog.Builder(this)
            .setTitle("काल्पनिक aggregate report").setMessage(report.display()).setPositiveButton("OK",null).show();
    }
    private void showMasterSettings(){
        if(role!=ProWorkspace.Role.MASTER_ADMIN)return;
        String[] options={"Master neutral default design","भाषा बदलें","Local assistance banner"};
        showMasterCardMenu("Settings",options,new int[]{R.drawable.master_icon_settings,R.drawable.master_icon_language,R.drawable.master_icon_info},n->{
            if(role!=ProWorkspace.Role.MASTER_ADMIN)return;
            if(n==0){
                Intent i=new Intent(this,com.boothmitra.pro.ui.workspace.WorkspacePreviewActivity.class);
                i.putExtra("fixture_role",role.name());i.putExtra("master_global_only",true);startActivity(i);
            }
            else if(n==1)new AlertDialog.Builder(this).setTitle("भाषा बदलें").setMessage("डेमो login स्क्रीन पर लौटकर भाषा बदलें। DB/queue सुरक्षित रहेगा।").setNegativeButton("रद्द",null).setPositiveButton("जाएँ",(a,b)->{
                Intent i=new Intent(this,MainActivity.class);finish();startActivity(i);
            }).show();
            else new AlertDialog.Builder(this).setTitle("Local assistance").setMessage("स्थानीय सहायता banner preview; कोई वास्तविक SOS संदेश नहीं भेजा गया।").setPositiveButton("OK",null).show();
        });
    }
    private void showMasterCardMenu(String title,String[] choices,int[] icons,java.util.function.IntConsumer select){
        new com.boothmitra.pro.ui.common.CardMenuUi(this,()->role==ProWorkspace.Role.MASTER_ADMIN).show(title,choices,icons,select);
    }
    private void moveAction(android.view.View layout,int id,int target){
        android.view.View child=layout.findViewById(id);
        if(child==null)throw new IllegalStateException("Missing grouped action");
        ((android.view.ViewGroup)child.getParent()).removeView(child);sections[target].addView(child);
    }
    private void showSection(int target){
        for(int n=0;n<sections.length;n++){
            sections[n].setVisibility(n==target?android.view.View.VISIBLE:android.view.View.GONE);
            tabs[n].setTextColor(n==target?GOLD:BLUE);
            tabs[n].setBackgroundColor(n==target?BLUE:Color.rgb(238,242,251));
            tabs[n].setSelected(n==target);
        }
    }
    private void show(String segment) {
        ProWorkspace.Centre found=null;
        for(ProWorkspace.Centre c:database.visible(role,""))if(c.vs.equals(segment)){found=c;break;}
        showCentre(found);
    }
    private void showCentre(ProWorkspace.Centre centre) {
        selectedCentre=centre!=null&&ProWorkspace.allowedDemo(role,centre)?centre:null;
        if(centrePanel!=null)centrePanel.show(role,selectedCentre,centreLocation(),database.photo(role,selectedCentre));
        if(editPin!=null)editPin.setEnabled(selectedCentre!=null&&ProWorkspace.canPreviewImport(role));
        if(mapButton!=null)mapButton.setEnabled(selectedCentre!=null);
        if(photoButton!=null)photoButton.setEnabled(selectedCentre!=null&&ProWorkspace.canPreviewImport(role));
        if(facilityButton!=null)facilityButton.setEnabled(selectedCentre!=null);
        if(shareCentreButton!=null)shareCentreButton.setEnabled(selectedCentre!=null);
        if(printPresetButton!=null)printPresetButton.setEnabled(selectedCentre!=null);
        status.setText(selectedCentre==null?"केंद्र: अनुमति नहीं":"केंद्र: "+selectedCentre.name+" • भाग "+selectedCentre.part);
    }
    private void renderCatalogue(){
        if(catalogue==null||search==null||preview==null)return;
        List<ProWorkspace.Centre> authorized=database.visible(role,"");
        List<ProWorkspace.Centre> matching=database.visible(role,search.getText().toString());
        // Source of truth is the authorized local catalogue, not the CSV picker selection.
        // This build remains demo-only even after importing a local public-centre file.
        dataBadge.setText("DEMO • Local DB • "+authorized.size()+" केंद्र");
        dataBadge.setContentDescription("Demo only, no real voter records. Local catalogue: "+authorized.size()+" permitted centres.");
        StringBuilder text=new StringBuilder("मतदान केंद्र ("+matching.size()+")\n");
        for(ProWorkspace.Centre c:matching) text.append(c.display()).append('\n');
        catalogue.setText(text.toString());int visibility=ProWorkspace.canPreviewImport(role)?android.view.View.VISIBLE:android.view.View.GONE;preview.setVisibility(visibility);importFile.setVisibility(visibility);exportFile.setVisibility(visibility);if(moduleImport!=null)moduleImport.setVisibility(visibility);
    }
    private boolean isFeatureAllowed(DemoFeatures.Feature f){return DemoFeatures.allows(role,f,featurePrefs.getBoolean(DemoFeatures.key(role,f),true));}
    private boolean feature(DemoFeatures.Feature f){
        if(isFeatureAllowed(f))return true;
        Toast.makeText(this,"इस डेमो भूमिका में feature बंद है",Toast.LENGTH_SHORT).show();return false;
    }
    private void configureFeatures(){
        if(role!=ProWorkspace.Role.MASTER_ADMIN){Toast.makeText(this,"केवल Master Admin डेमो configuration",Toast.LENGTH_SHORT).show();return;}
        String[] roles={"Admin","Operator","Candidate"};
        ProWorkspace.Role[] values={ProWorkspace.Role.ADMIN,ProWorkspace.Role.OPERATOR,ProWorkspace.Role.CANDIDATE};
        showMasterCardMenu("डेमो भूमिका चुनें",roles,new int[]{R.drawable.master_icon_candidate,R.drawable.master_icon_candidate,R.drawable.master_icon_candidate},i->{
            if(role!=ProWorkspace.Role.MASTER_ADMIN)return;
            ProWorkspace.Role target=values[i];DemoFeatures.Feature[] features=DemoFeatures.Feature.values();String[] labels=new String[features.length];boolean[] enabled=new boolean[features.length];
            for(int n=0;n<features.length;n++){labels[n]=features[n].name()+(DemoFeatures.base(target,features[n])?"":" (role ceiling — denied)");enabled[n]=DemoFeatures.base(target,features[n])&&featurePrefs.getBoolean(DemoFeatures.key(target,features[n]),true);}
            new AlertDialog.Builder(this).setTitle("डेमो feature permissions").setMultiChoiceItems(labels,enabled,(a,n,on)->{
                enabled[n]=DemoFeatures.base(target,features[n])&&on;
                if(!enabled[n]&&on)((AlertDialog)a).getListView().setItemChecked(n,false);
            }).setNegativeButton("रद्द",null).setPositiveButton("सेव",(a,b)->{
                if(role!=ProWorkspace.Role.MASTER_ADMIN)return;android.content.SharedPreferences.Editor editor=featurePrefs.edit();
                for(int n=0;n<features.length;n++)editor.putBoolean(DemoFeatures.key(target,features[n]),enabled[n]);editor.apply();
                Toast.makeText(this,"स्थानीय demo toggles सेव हुए",Toast.LENGTH_SHORT).show();
            }).show();
        });
    }
    private void scanCentre(){
        if(!feature(DemoFeatures.Feature.QR))return;
        final ProWorkspace.Role scannedRole=role;
        GmsBarcodeScannerOptions options=new GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build();
        GmsBarcodeScanning.getClient(this,options).startScan().addOnSuccessListener(code->{
            if(isFinishing()||isDestroyed()||scannedRole!=role||!isFeatureAllowed(DemoFeatures.Feature.QR))return;
            ProWorkspace.Centre c=CentreQr.resolve(role,database.visible(role,""),code.getRawValue());
            if(c==null){Toast.makeText(this,"अनुमत केंद्र QR नहीं है।",Toast.LENGTH_SHORT).show();return;}
            try{database.recordCentreAction(role,c,"CENTRE_QR_OPEN");showCentre(c);}catch(RuntimeException e){Toast.makeText(this,"केंद्र QR रिकॉर्ड नहीं खुला",Toast.LENGTH_SHORT).show();}
        }).addOnFailureListener(error->{if(!isFinishing())Toast.makeText(this,"QR scanner उपलब्ध नहीं। Play services जांचें।",Toast.LENGTH_SHORT).show();});
    }
    @Override protected void onResume(){super.onResume();if(demoAcknowledged)refreshMapLabels();}
    private String mapLabel(com.boothmitra.pro.workspace.MapPresentation.Label key){
        com.boothmitra.pro.workspace.MapPresentationStore p=new com.boothmitra.pro.workspace.MapPresentationStore(getSharedPreferences("pro_v17_design_fixture",MODE_PRIVATE));
        return p.label(com.boothmitra.pro.workspace.MapPresentation.assignedWorkspace(role.name()),key,EntryLanguage.display(savedLanguage()));
    }
    private void refreshMapLabels(){
        if(mapButton!=null){mapButton.setText(mapLabel(com.boothmitra.pro.workspace.MapPresentation.Label.MAP));mapButton.setContentDescription("DEMO public centre: "+mapButton.getText());}
        if(editPin!=null){editPin.setText(mapLabel(com.boothmitra.pro.workspace.MapPresentation.Label.MANUAL_PIN));editPin.setContentDescription("DEMO public centre: "+editPin.getText());}
    }
    private void openMap(){
        if(selectedCentre==null||!ProWorkspace.allowedDemo(role,selectedCentre)){Toast.makeText(this,"पहले केंद्र चुनें",Toast.LENGTH_SHORT).show();return;}
        Intent intent=new Intent(this,FieldSurveyMapActivity.class);
        intent.putExtra("centre_key",selectedCentre.key());intent.putExtra("role",role.name());
        startActivityForResult(intent,OPEN_MAP);
    }
    private String centreLocation(){
        String location=database.location(role,selectedCentre);
        String landmark=database.landmark(role,selectedCentre);
        return location+(landmark.isEmpty()?"":"\nसार्वजनिक landmark: "+landmark);
    }
    private void shareCentre(){
        if(!feature(DemoFeatures.Feature.SHARE))return;
        if(selectedCentre==null||!ProWorkspace.allowedDemo(role,selectedCentre)){Toast.makeText(this,"पहले केंद्र चुनें",Toast.LENGTH_SHORT).show();return;}
        Intent send=new Intent(Intent.ACTION_SEND);send.setType("text/plain");send.putExtra(Intent.EXTRA_TEXT,"DEMO सार्वजनिक केंद्र\n"+selectedCentre.display()+"\n"+centreLocation());
        try{startActivity(Intent.createChooser(send,"सार्वजनिक केंद्र की जानकारी"));database.recordCentreAction(role,selectedCentre,"CENTRE_SHARE_CHOOSER");}catch(RuntimeException e){Toast.makeText(this,"शेयर विकल्प या audit उपलब्ध नहीं",Toast.LENGTH_SHORT).show();}
    }
    private void openBackupPicker(){
        if(!feature(DemoFeatures.Feature.BACKUP)||!ProWorkspace.canPreviewImport(role))return;
        new AlertDialog.Builder(this).setTitle("Encrypted demo snapshot").setMessage("केवल काल्पनिक सार्वजनिक केंद्र IDs और अंतिम सुविधा जाँच। पूरा SQLite/पुरानी sync_queue, फोटो या निजी डेटा export नहीं होगा। पुराना डेटा नहीं बदलेगा।").setNegativeButton("रद्द",null).setPositiveButton("फाइल चुनें",(d,w)->{
            backupRole=role;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"Pro-public-fixture-backup.encrypted.json");startActivityForResult(i,CREATE_BACKUP);
        }).show();
    }
    private void requestBackupPassphrase(Uri uri,ProWorkspace.Role confirmed){
        if(confirmed!=role||!isFeatureAllowed(DemoFeatures.Feature.BACKUP)||!ProWorkspace.canPreviewImport(role))return;
        LinearLayout form=new LinearLayout(this);form.setOrientation(1);
        EditText p=new EditText(this),q=new EditText(this);
        for(EditText field:new EditText[]{p,q}){field.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);form.addView(field);}
        p.setHint("Passphrase (12+ characters)");q.setHint("Repeat passphrase");
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Encrypted snapshot password").setView(form).setNegativeButton("रद्द",(d,w)->{p.setText("");q.setText("");}).setPositiveButton("सेव",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            int n=p.length();if(n<12||n>128||q.length()!=n){q.setError("12–128 characters, दोनों समान");return;}
            char[] pass=new char[n],check=new char[n];p.getText().getChars(0,n,pass,0);q.getText().getChars(0,n,check,0);boolean matches=java.util.Arrays.equals(pass,check);java.util.Arrays.fill(check,'\0');
            if(!matches){java.util.Arrays.fill(pass,'\0');q.setError("Passphrase मेल नहीं खाता");return;}
            if(role!=confirmed||!isFeatureAllowed(DemoFeatures.Feature.BACKUP)){java.util.Arrays.fill(pass,'\0');dialog.dismiss();return;}
            com.boothmitra.pro.backup.PublicFacilitySnapshot snapshot;
            try{snapshot=database.publicSnapshot(confirmed);}catch(RuntimeException e){java.util.Arrays.fill(pass,'\0');Toast.makeText(this,"Snapshot तैयार नहीं हुआ",Toast.LENGTH_LONG).show();dialog.dismiss();return;}
            p.setText("");q.setText("");dialog.dismiss();
            android.content.ContentResolver resolver=getContentResolver();
            new Thread(()->{boolean ok=false;try{com.boothmitra.pro.backup.EncryptedSnapshotWriter.write(resolver,uri,snapshot,pass);ok=true;}catch(Exception ignored){}finally{java.util.Arrays.fill(pass,'\0');}
                boolean result=ok;runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())Toast.makeText(this,result?"Encrypted snapshot सेव हुई":"Backup नहीं बना; पुराना डेटा सुरक्षित",Toast.LENGTH_LONG).show();});}).start();
        }));dialog.setOnDismissListener(d->{p.setText("");q.setText("");});dialog.show();
    }
    private void choosePrintPreset(){
        if(!feature(DemoFeatures.Feature.PDF_EXPORT))return;
        if(selectedCentre==null||!ProWorkspace.allowedDemo(role,selectedCentre)){Toast.makeText(this,"पहले केंद्र चुनें",Toast.LENGTH_SHORT).show();return;}
        final String key=selectedCentre.key();final ProWorkspace.Role current=role;
        new AlertDialog.Builder(this).setTitle("डेमो A4 लेआउट चुनें").setItems(PrintPresets.LABELS,(d,i)->{
            if(selectedCentre==null||role!=current||!selectedCentre.key().equals(key))return;
            presetPending=PrintPresets.Preset.values()[i];presetKey=key;presetRole=current;
            Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.setType("application/pdf");intent.addCategory(Intent.CATEGORY_OPENABLE);intent.putExtra(Intent.EXTRA_TITLE,"Pro-DEMO-"+presetPending.name()+".pdf");startActivityForResult(intent,CREATE_PUBLIC_PRESET);
        }).show();
    }
    private void openFacilitySurvey(){
        if(role!=ProWorkspace.Role.CANDIDATE&&!feature(DemoFeatures.Feature.FACILITY))return;
        if(selectedCentre==null||!ProWorkspace.allowedDemo(role,selectedCentre)){Toast.makeText(this,"पहले केंद्र चुनें",Toast.LENGTH_SHORT).show();return;}
        final ProWorkspace.Role selectedRole=role;final ProWorkspace.Centre c=selectedCentre;final String revision=database.latestFacilityId(role,c);
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(12),dp(8),dp(12),dp(8));
        TextView history=new TextView(this);String past=database.facilityHistory(role,c);
        history.setText("स्थानीय pending: "+database.pendingFacilityCount(role,c)+" (sync कनेक्ट नहीं)\nपिछली 5 सुविधा जाँचें:\n"+(past.isEmpty()?"अभी कोई जाँच नहीं":past));form.addView(history);
        if(!FacilitySurvey.canEdit(role,c)){
            new AlertDialog.Builder(this).setTitle("सार्वजनिक सुविधा — केवल देखें").setView(form).setPositiveButton("ठीक",null).show();return;
        }
        TextView label=new TextView(this);label.setText("सार्वजनिक भवन का प्रकार");form.addView(label);
        Spinner category=new Spinner(this);category.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,FacilitySurvey.CATEGORY));form.addView(category);
        TextView label2=new TextView(this);label2.setText("भवन की स्थिति");form.addView(label2);
        Spinner condition=new Spinner(this);condition.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,FacilitySurvey.CONDITION));form.addView(condition);
        android.widget.CheckBox ramp=new android.widget.CheckBox(this);ramp.setText("रैंप उपलब्ध");form.addView(ramp);
        android.widget.CheckBox water=new android.widget.CheckBox(this);water.setText("पीने का पानी उपलब्ध");form.addView(water);
        android.widget.CheckBox signage=new android.widget.CheckBox(this);signage.setText("निर्देश संकेत उपलब्ध");form.addView(signage);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        new AlertDialog.Builder(this).setTitle("केंद्र सुविधा जाँच (डेमो)").setView(scroll).setNegativeButton("रद्द",null).setPositiveButton("सेव",(d,w)->{
            try{if(role!=selectedRole||selectedCentre==null||!selectedCentre.key().equals(c.key()))throw new SecurityException("Scope changed");boolean saved=database.saveFacilitySurvey(selectedRole,c,category.getSelectedItemPosition(),condition.getSelectedItemPosition(),ramp.isChecked(),water.isChecked(),signage.isChecked(),revision);Toast.makeText(this,saved?"स्थानीय सर्वे और pending queue सेव":"नई समीक्षा मौजूद है। दोबारा खोलें; पुराना रिकॉर्ड सुरक्षित।",Toast.LENGTH_LONG).show();}
            catch(RuntimeException ex){Toast.makeText(this,"सुविधा जाँच सेव नहीं हुई",Toast.LENGTH_LONG).show();}
        }).show();
    }
    private void selectCentrePhoto(){
        if(selectedCentre==null||!ProWorkspace.canPreviewImport(role))return;
        photoPickerKey=selectedCentre.key();photoPickerRole=role;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.setType("image/*");intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent,OPEN_PHOTO);
    }
    private void editDemoPin(){
        ProWorkspace.Centre c=selectedCentre;ProWorkspace.Role approvedRole=role;
        if(c==null||!ProWorkspace.canPreviewImport(role))return;
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);
        EditText lat=new EditText(this);lat.setHint("Demo latitude");fields.addView(lat);
        EditText lng=new EditText(this);lng.setHint("Demo longitude");fields.addView(lng);
        new AlertDialog.Builder(this).setTitle(mapLabel(com.boothmitra.pro.workspace.MapPresentation.Label.LOCATION)+" • काल्पनिक सार्वजनिक केंद्र").setView(fields)
            .setNegativeButton("रद्द",null).setPositiveButton("सेव",(d,w)->{
                try{if(role!=approvedRole||selectedCentre!=c)throw new SecurityException();
                    database.savePin(role,c,Double.parseDouble(lat.getText().toString()),Double.parseDouble(lng.getText().toString()));showCentre(c);
                }catch(RuntimeException ex){Toast.makeText(this,"सही डेमो निर्देशांक दर्ज करें।",Toast.LENGTH_SHORT).show();}
            }).show();
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if(request==MASTER_CANDIDATE_PREVIEW||request==MASTER_AI_PREVIEW){
            if(result==RESULT_OK&&data!=null&&role==ProWorkspace.Role.MASTER_ADMIN){
                String action=data.getStringExtra("master_demo_action");
                if(request==MASTER_CANDIDATE_PREVIEW&&"GLOBAL_ROLE_DEFAULTS".equals(action))configureFeatures();
                if(request==MASTER_AI_PREVIEW&&"OFFLINE_GUIDE".equals(action)&&masterOfflineGuide!=null)masterOfflineGuide.performClick();
            }
            return;
        }
        if(request==QR_ENTRY_PREVIEW||request==OTP_LOGIN_PREVIEW){
            if(result==RESULT_OK&&!demoAcknowledged&&!choosingLanguage){
                role=request==OTP_LOGIN_PREVIEW&&data!=null?DemoEntryRouter.parse(data.getStringExtra(DemoEntryRouter.ROLE_RESULT)):ProWorkspace.Role.OPERATOR;
                openDemo();
            }
            return;
        }
        if(request==CREATE_TURNOUT_PDF){
            ProWorkspace.Role approved=turnoutPickerRole;turnoutPickerRole=null;
            if(approved==role&&isFeatureAllowed(DemoFeatures.Feature.PDF_EXPORT)&&result==RESULT_OK&&data!=null&&data.getData()!=null)
                saveDemoTurnout(data.getData(),approved);
            return;
        }
        if(request==CREATE_BACKUP){ProWorkspace.Role approved=backupRole;backupRole=null;if(result==RESULT_OK&&data!=null&&data.getData()!=null&&approved==role)requestBackupPassphrase(data.getData(),approved);return;}
        if(request==CREATE_PUBLIC_PRESET){
            final PrintPresets.Preset preset=presetPending;final ProWorkspace.Centre c=selectedCentre;final ProWorkspace.Role confirmed=presetRole;final String key=presetKey;
            presetPending=null;presetKey=null;presetRole=null;
            if(!isFeatureAllowed(DemoFeatures.Feature.PDF_EXPORT)||result!=RESULT_OK||data==null||data.getData()==null||preset==null||c==null||role!=confirmed||!c.key().equals(key)||!ProWorkspace.allowedDemo(role,c))return;
            final Uri output=data.getData();final String photo=database.photo(role,c);final android.content.Context app=getApplicationContext();
            new Thread(()->{PdfDocument doc=null;boolean ok=false;try{doc=PublicInfoPdf.create(app,preset,c,photo);try(OutputStream stream=app.getContentResolver().openOutputStream(output,"w")){if(stream==null)throw new java.io.IOException();doc.writeTo(stream);stream.flush();}ok=true;}catch(Exception ignored){}finally{if(doc!=null)doc.close();}
                boolean success=ok;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;if(success){try{database.recordCentreAction(confirmed,c,"PUBLIC_PRESET_PDF_SAVED");}catch(RuntimeException e){Toast.makeText(this,"PDF बनी, audit सेव नहीं",Toast.LENGTH_LONG).show();return;}}Toast.makeText(this,success?"डेमो PDF सेव हुई":"PDF सेव नहीं हुई",Toast.LENGTH_LONG).show();});}).start();
            return;
        }
        if(request==OPEN_MAP){
            if(selectedCentre!=null&&centrePanel!=null)centrePanel.show(role,selectedCentre,centreLocation(),database.photo(role,selectedCentre));
            return;
        }
        if(request==OPEN_PHOTO){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null&&photoPickerRole==role&&selectedCentre!=null&&selectedCentre.key().equals(photoPickerKey)){
                try{
                    Uri uri=data.getData();String mime=getContentResolver().getType(uri);
                    if(!"content".equals(uri.getScheme())||mime==null||!mime.startsWith("image/"))throw new IllegalArgumentException();
                    getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    database.savePhoto(role,selectedCentre,uri.toString());
                    centrePanel.show(role,selectedCentre,centreLocation(),database.photo(role,selectedCentre));
                }catch(RuntimeException e){Toast.makeText(this,"फोटो की अनुमति नहीं मिली।",Toast.LENGTH_LONG).show();}
            }
            photoPickerKey=null;photoPickerRole=null;return;
        }
        if ((request==OPEN_CSV||request==CREATE_CSV) && result==RESULT_OK && data!=null && data.getData()!=null) {
            if(pickerRole!=role||!ProWorkspace.canPreviewImport(role)||(request==CREATE_CSV&&!isFeatureAllowed(DemoFeatures.Feature.PDF_EXPORT))){Toast.makeText(this,"भूमिका बदली; डेटा नहीं खोला",Toast.LENGTH_SHORT).show();return;}
            try {
                if(request==OPEN_CSV){
                    try(InputStream in=getContentResolver().openInputStream(data.getData())){
                        List<ProWorkspace.Centre> rows=MultiSourceDataImporter.preview(role,in);
                        ProWorkspace.Role approvedRole=role;
                        catalogue.setText("पूर्वावलोकन: "+rows.size()+" केंद्र; कोई डेटा सेव नहीं हुआ।");
                        new AlertDialog.Builder(this).setTitle("केवल काल्पनिक सार्वजनिक केंद्र डेटा सेव करें?").setMessage(rows.size()+" केंद्र").setNegativeButton("रद्द",null).setPositiveButton("सेव",(d,w)->{
                            try{if(role!=approvedRole)throw new SecurityException();database.savePreview(role,rows);renderCatalogue();show(ConstituencyDemo.SEGMENT_A);Toast.makeText(this,"केंद्र सेव हुए।",Toast.LENGTH_SHORT).show();}
                            catch(RuntimeException ex){Toast.makeText(this,"केंद्र सेव नहीं हुए।",Toast.LENGTH_SHORT).show();}
                        }).show();
                    }
                } else {
                    StringBuilder csv=new StringBuilder(ProWorkspace.HEADER).append('\n');
                    for(ProWorkspace.Centre c:database.visible(role,""))csv.append(c.state).append(',').append(c.election).append(',').append(c.ls).append(',').append(c.vs).append(',').append(c.sector).append(',').append(c.part).append(',').append(c.name).append('\n');
                    try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"w")){if(out==null)throw new java.io.IOException("Cannot open");out.write(csv.toString().getBytes(StandardCharsets.UTF_8));}
                    Toast.makeText(this,"डेमो CSV सेव हुई",Toast.LENGTH_SHORT).show();
                }
            } catch(Exception ex){Toast.makeText(this,"CSV स्वीकार/सेव नहीं हुई",Toast.LENGTH_LONG).show();}
            finally {pickerRole=null;}
            return;
        }
        if(request==CREATE_REVIEW_PDF && reviewPickerRole==role && isFeatureAllowed(DemoFeatures.Feature.QA) && isFeatureAllowed(DemoFeatures.Feature.PDF_EXPORT) && result==RESULT_OK && data!=null && data.getData()!=null){
            writeReviewPdf(data);return;
        }
        if (request != CREATE_PDF || reportPickerRole!=role || !isFeatureAllowed(DemoFeatures.Feature.PDF_EXPORT) || result != RESULT_OK || data == null || data.getData() == null) return;
        PdfDocument document = new PdfDocument();
        PdfDocument.Page page = document.startPage(new PdfDocument.PageInfo.Builder(595,842,1).create());
        Canvas canvas = page.getCanvas();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); paint.setColor(BLUE); paint.setTextSize(24);
        canvas.drawText("Booth Mitra Pro - A4 DEMO", 42,64,paint);
        paint.setTextSize(16); paint.setColor(Color.BLACK); int y = 108;
        for (String line : report.display().split("\n")) { canvas.drawText(line,42,y,paint); y += 30; }
        paint.setTextSize(12); canvas.drawText("Fictional data only. Not an official election result.",42,y+30,paint);
        document.finishPage(page);
        try (OutputStream out = getContentResolver().openOutputStream(data.getData(),"w")) {
            if (out == null) throw new java.io.IOException("Unable to open chosen file");
            document.writeTo(out); out.flush();
            Toast.makeText(this,"डेमो PDF सेव हुई",Toast.LENGTH_SHORT).show();
        } catch (Exception ex) {
            Toast.makeText(this,"PDF सेव नहीं हुई",Toast.LENGTH_LONG).show();
        } finally { document.close(); }
    }
    /** Entirely fictional aggregate exercise; no individual or live turnout observations. */
    private void saveDemoTurnout(Uri output,ProWorkspace.Role approved){
        boolean saved=false;PdfDocument doc=new PdfDocument();
        try{
            if(!"content".equals(output.getScheme()))throw new IllegalArgumentException("Document URI required");
            PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,1).create());
            Canvas c=page.getCanvas();Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(BLUE);p.setTextSize(22);
            c.drawText("Booth Mitra Pro - DEMO ONLY",42,64,p);
            p.setColor(Color.BLACK);p.setTextSize(15);int y=110;
            String[] lines={"Fictional aggregate turnout exercise (no live data)","Example population: 500","Example voted total: 240","Example pending total: 260","Generated: "+new java.util.Date(),"No personal records or official election results."};
            for(String line:lines){c.drawText(line,42,y,p);y+=28;}
            doc.finishPage(page);
            try(OutputStream stream=getContentResolver().openOutputStream(output,"w")){
                if(stream==null)throw new java.io.IOException("Cannot open output");
                doc.writeTo(stream);stream.flush();
            }
            saved=true;
        }catch(Exception ex){Toast.makeText(this,"डेमो PDF सेव नहीं हुई",Toast.LENGTH_LONG).show();}
        finally{doc.close();}
        if(!saved)return;
        Toast.makeText(this,"कुल डेमो PDF सेव हुई",Toast.LENGTH_SHORT).show();
        if(approved!=role||!isFeatureAllowed(DemoFeatures.Feature.SHARE))return;
        new AlertDialog.Builder(this).setTitle("Aggregate DEMO PDF").setMessage("PDF सेव हुई। शेयर करने के लिए ऐप स्वयं चुनें।")
            .setNegativeButton("बंद",null).setPositiveButton("PDF शेयर",(d,w)->{
                if(approved!=role||!isFeatureAllowed(DemoFeatures.Feature.SHARE)||!isFeatureAllowed(DemoFeatures.Feature.PDF_EXPORT))return;
                Intent share=new Intent(Intent.ACTION_SEND);share.setType("application/pdf");share.putExtra(Intent.EXTRA_STREAM,output);
                share.setClipData(android.content.ClipData.newRawUri("Aggregate demo PDF",output));
                share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try{startActivity(Intent.createChooser(share,"PDF शेयर"));}catch(RuntimeException ex){Toast.makeText(this,"PDF शेयर ऐप उपलब्ध नहीं",Toast.LENGTH_LONG).show();}
            }).show();
    }
    private void writeReviewPdf(Intent data){
        PdfDocument document=null;try{document=SingleQrOmrPdfPrinter.create();try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"w")){
            if(out==null)throw new java.io.IOException("Cannot open output");document.writeTo(out);out.flush();}
            Toast.makeText(this,"1 QR + 200 QA slot शीट सेव हुई",Toast.LENGTH_SHORT).show();
        }catch(Exception ex){Toast.makeText(this,"समीक्षा शीट सेव नहीं हुई",Toast.LENGTH_LONG).show();}finally{if(document!=null)document.close();}
    }
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
}
