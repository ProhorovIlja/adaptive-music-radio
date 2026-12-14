package io.github.prohorovilja.radio.gta;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import radio.adaptive.NativeLink;

/** External share receiver. Accepts only text containing an unambiguous YouTube song ID.
 * No external input can trigger network requests, account writes or playback.
 */
public final class RadioShareActivity extends Activity {
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        Intent incoming=getIntent();
        String id=null;
        try{
            if(incoming!=null&&Intent.ACTION_SEND.equals(incoming.getAction())&&
                "text/plain".equals(incoming.getType())){
                CharSequence text=incoming.getCharSequenceExtra(Intent.EXTRA_TEXT);
                if(text!=null&&text.length()<=8192)id=NativeLink.videoId(text.toString());
            }
        }catch(RuntimeException ignored){}
        if(id==null){
            new AlertDialog.Builder(this).setTitle("Adaptive Music Radio")
                .setMessage("Share one YouTube or YouTube Music song link.")
                .setPositiveButton("Close",(d,w)->finish()).setOnCancelListener(d->finish()).show();
            return;
        }
        // Only a validated ID is forwarded, never the received Intent, flags or other extras.
        startActivity(new Intent(this,AdaptiveRadioActivity.class).putExtra("seed_id",id));
        finish();
    }
}
