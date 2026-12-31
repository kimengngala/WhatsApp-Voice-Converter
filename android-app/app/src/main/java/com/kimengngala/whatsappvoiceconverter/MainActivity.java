package com.kimengngala.whatsappvoiceconverter;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {

    private static final int PICK_AUDIO = 100;
    private Uri selectedAudio;
    private TextView fileLabel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(32, 32, 32, 32);

        TextView title = new TextView(this);
        title.setText("WhatsApp Voice Converter");
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);

        fileLabel = new TextView(this);
        fileLabel.setText("No audio selected");
        fileLabel.setTextSize(16);
        fileLabel.setPadding(0, 32, 0, 32);
        fileLabel.setGravity(Gravity.CENTER);

        Button selectButton = new Button(this);
        selectButton.setText("Select OGG Audio");
        selectButton.setOnClickListener(v -> selectAudio());

        Button shareButton = new Button(this);
        shareButton.setText("Share Audio");
        shareButton.setOnClickListener(v -> shareAudio());

        layout.addView(title);
        layout.addView(fileLabel);
        layout.addView(selectButton);
        layout.addView(shareButton);

        setContentView(layout);
    }

    private void selectAudio() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("audio/ogg");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, PICK_AUDIO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_AUDIO && resultCode == RESULT_OK
                && data != null && data.getData() != null) {

            Uri source = data.getData();

            try {
                File directory = new File(getFilesDir(), "shared_audio");
                if (!directory.exists() && !directory.mkdirs()) {
                    throw new Exception("Cannot create audio directory");
                }

                File destination = new File(directory, "selected_voice.ogg");

                try (InputStream input = getContentResolver().openInputStream(source);
                     OutputStream output = new FileOutputStream(destination)) {

                    if (input == null) {
                        throw new Exception("Cannot read selected audio");
                    }

                    byte[] buffer = new byte[8192];
                    int count;

                    while ((count = input.read(buffer)) != -1) {
                        output.write(buffer, 0, count);
                    }
                }

                selectedAudio = FileProvider.getUriForFile(
                        this,
                        getPackageName() + ".fileprovider",
                        destination
                );

                fileLabel.setText("Selected: " + destination.getName());

            } catch (Exception e) {
                selectedAudio = null;
                Toast.makeText(this, "Could not load audio: " + e.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void shareAudio() {
        if (selectedAudio == null) {
            Toast.makeText(this, "Select an audio file first",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("audio/ogg");
        intent.putExtra(Intent.EXTRA_STREAM, selectedAudio);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        startActivity(Intent.createChooser(intent, "Share voice audio"));
    }
}
