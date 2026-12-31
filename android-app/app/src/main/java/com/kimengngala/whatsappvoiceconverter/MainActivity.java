package com.kimengngala.whatsappvoiceconverter;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.ReturnCode;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {

    private static final int PICK_VIDEO = 100;

    private Uri selectedVideo;
    private Uri convertedAudio;

    private TextView fileLabel;
    private TextView statusLabel;
    private ProgressBar progressBar;
    private Button convertButton;
    private Button shareButton;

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

        TextView description = new TextView(this);
        description.setText("Select a video and extract its audio.");
        description.setTextSize(15);
        description.setGravity(Gravity.CENTER);
        description.setPadding(0, 24, 0, 24);

        fileLabel = new TextView(this);
        fileLabel.setText("No video selected");
        fileLabel.setTextSize(16);
        fileLabel.setGravity(Gravity.CENTER);
        fileLabel.setPadding(0, 16, 0, 16);

        statusLabel = new TextView(this);
        statusLabel.setText("Ready");
        statusLabel.setGravity(Gravity.CENTER);
        statusLabel.setPadding(0, 12, 0, 12);

        progressBar = new ProgressBar(this);
        progressBar.setIndeterminate(true);
        progressBar.setVisibility(View.GONE);

        Button selectButton = new Button(this);
        selectButton.setText("SELECT VIDEO");
        selectButton.setOnClickListener(v -> selectVideo());

        convertButton = new Button(this);
        convertButton.setText("CONVERT VIDEO");
        convertButton.setEnabled(false);
        convertButton.setOnClickListener(v -> convertVideo());

        shareButton = new Button(this);
        shareButton.setText("SHARE AUDIO");
        shareButton.setEnabled(false);
        shareButton.setOnClickListener(v -> shareAudio());

        layout.addView(title);
        layout.addView(description);
        layout.addView(fileLabel);
        layout.addView(selectButton);
        layout.addView(convertButton);
        layout.addView(progressBar);
        layout.addView(statusLabel);
        layout.addView(shareButton);

        setContentView(layout);
    }

    private void selectVideo() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        startActivityForResult(intent, PICK_VIDEO);
    }

    @Override
    protected void onActivityResult(
            int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_VIDEO && resultCode == RESULT_OK
                && data != null && data.getData() != null) {

            selectedVideo = data.getData();
            convertedAudio = null;

            fileLabel.setText("Selected: " + getFileName(selectedVideo));
            statusLabel.setText("Video ready for conversion.");

            convertButton.setEnabled(true);
            shareButton.setEnabled(false);
        }
    }

    private String getFileName(Uri uri) {
        String name = "Selected video";

        try (Cursor cursor = getContentResolver().query(
                uri, null, null, null, null)) {

            if (cursor != null
                    && cursor.moveToFirst()) {

                int index = cursor.getColumnIndex(
                        OpenableColumns.DISPLAY_NAME);

                if (index >= 0) {
                    name = cursor.getString(index);
                }
            }
        } catch (Exception ignored) {
        }

        return name;
    }

    private void convertVideo() {
        if (selectedVideo == null) {
            return;
        }

        convertButton.setEnabled(false);
        shareButton.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        statusLabel.setText("Preparing video...");

        new Thread(() -> {
            try {
                File input = new File(getCacheDir(), "input_video");
                File directory = new File(getFilesDir(), "shared_audio");

                if (!directory.exists() && !directory.mkdirs()) {
                    throw new Exception("Cannot create output directory");
                }

                File output = new File(directory, "converted_voice.ogg");

                if (output.exists() && !output.delete()) {
                    throw new Exception("Cannot replace previous audio");
                }

                try (InputStream stream =
                             getContentResolver().openInputStream(selectedVideo);
                     OutputStream destination =
                             new FileOutputStream(input)) {

                    if (stream == null) {
                        throw new Exception("Cannot read selected video");
                    }

                    byte[] buffer = new byte[8192];
                    int count;

                    while ((count = stream.read(buffer)) != -1) {
                        destination.write(buffer, 0, count);
                    }
                }

                runOnUiThread(() ->
                        statusLabel.setText("Converting audio..."));

                String[] command = {
                        "-hide_banner",
                        "-y",
                        "-i", input.getAbsolutePath(),
                        "-map", "0:a:0",
                        "-vn",
                        "-ac", "1",
                        "-ar", "48000",
                        "-c:a", "libopus",
                        "-b:a", "32k",
                        "-vbr", "on",
                        "-application", "voip",
                        "-compression_level", "10",
                        "-map_metadata", "-1",
                        output.getAbsolutePath()
                };

                FFmpegKit.executeWithArgumentsAsync(command, session -> {
                    boolean success = ReturnCode.isSuccess(
                            session.getReturnCode());

                    runOnUiThread(() -> {
                        progressBar.setVisibility(View.GONE);
                        convertButton.setEnabled(true);

                        if (success && output.exists()
                                && output.length() > 0) {

                            convertedAudio = FileProvider.getUriForFile(
                                    this,
                                    getPackageName() + ".fileprovider",
                                    output
                            );

                            statusLabel.setText("Conversion successful!");
                            shareButton.setEnabled(true);

                            Toast.makeText(
                                    this,
                                    "Audio converted successfully.",
                                    Toast.LENGTH_LONG
                            ).show();

                        } else {
                            convertedAudio = null;
                            statusLabel.setText("Conversion failed.");

                            Toast.makeText(
                                    this,
                                    "Could not convert this video. Check that it contains audio.",
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    });
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    convertButton.setEnabled(true);
                    statusLabel.setText("Conversion failed.");

                    Toast.makeText(
                            this,
                            "Error: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
            }
        }).start();
    }

    private void shareAudio() {
        if (convertedAudio == null) {
            Toast.makeText(
                    this,
                    "Convert a video first.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("audio/ogg");
        intent.putExtra(Intent.EXTRA_STREAM, convertedAudio);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        startActivity(Intent.createChooser(
                intent, "Share converted audio"));
    }
}
