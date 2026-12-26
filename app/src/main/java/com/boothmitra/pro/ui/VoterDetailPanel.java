package com.boothmitra.pro.ui;

import android.view.View;
import android.widget.TextView;
import android.widget.ImageView;
import com.boothmitra.pro.data.VoterPhotoDriveHelper;
import com.boothmitra.pro.ProWorkspace;
import com.boothmitra.pro.R;

/** Public centre metadata only. No voter identity or attendance data. */
public final class VoterDetailPanel {
    private final TextView detail;
    private final TextView locationBadge;
    private final ImageView image;
    public VoterDetailPanel(View root) { detail=root.findViewById(R.id.tv_centre_detail);locationBadge=root.findViewById(R.id.tv_centre_location_status);image=root.findViewById(R.id.iv_centre_photo); }
    public void show(ProWorkspace.Role role, ProWorkspace.Centre centre,String location,String uri) {
        boolean allowed=centre!=null && ProWorkspace.allowedDemo(role,centre);
        detail.setText(allowed ? centre.display() : "कोई अनुमत केंद्र नहीं चुना गया।");
        locationBadge.setVisibility(allowed?View.VISIBLE:View.GONE);
        if(allowed){
            String value=location==null?"":location;
            final String missing="लोकेशन अभी उपलब्ध नहीं";
            boolean absent=value.isEmpty()||value.startsWith(missing);
            String suffix=value.startsWith(missing)?value.substring(missing.length()):"";
            locationBadge.setText(absent?"लोकेशन: —"+suffix:"लोकेशन: "+value);
            locationBadge.setContentDescription(absent?missing+suffix:"लोकेशन: "+value);
        }else{locationBadge.setText("");locationBadge.setContentDescription(null);}
        VoterPhotoDriveHelper.loadIntoViewOnly(image.getContext(),image,allowed?uri:"");
    }
}
