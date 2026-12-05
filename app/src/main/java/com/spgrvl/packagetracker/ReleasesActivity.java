package com.spgrvl.packagetracker;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Lists the app's releases published on GitHub, with their notes, and marks the installed one. */
public class ReleasesActivity extends AppCompatActivity {
    private static final String TAG = "ReleasesActivity";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build();
    private RecyclerView releasesRv;
    private View progress;
    private View messageLayout;
    private TextView message;
    private View tryAgain;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Enable edge-to-edge display
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_releases);
        setTitle(R.string.releases_pref);
        Objects.requireNonNull(getSupportActionBar()).setDisplayHomeAsUpEnabled(true);

        View rootView = findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
            androidx.core.graphics.Insets systemBarsInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBarsInsets.left, systemBarsInsets.top, systemBarsInsets.right, systemBarsInsets.bottom);
            return insets;
        });

        releasesRv = findViewById(R.id.releasesRv);
        releasesRv.setLayoutManager(new LinearLayoutManager(this));
        progress = findViewById(R.id.releasesProgress);
        messageLayout = findViewById(R.id.releasesMessageLayout);
        message = findViewById(R.id.releasesMessage);
        tryAgain = findViewById(R.id.releasesTryAgain);
        tryAgain.setOnClickListener(v -> load());
        findViewById(R.id.releasesOpenGitHub).setOnClickListener(v -> openUrl(this, Releases.PAGE_URL));

        load();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        messageLayout.setVisibility(View.GONE);
        releasesRv.setVisibility(View.GONE);

        String installed = installedVersion();
        String language = WhatsNew.notesLanguage(this);
        executor.execute(() -> {
            List<Releases.Release> releases = null;
            try {
                String json = get(Releases.API_URL);
                if (json != null) {
                    releases = Releases.parse(json, installed);
                    for (Releases.Release release : releases) {
                        release.notes = notes(release, language);
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "Couldn't load the releases", e);
            }
            List<Releases.Release> result = releases;
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) show(result);
            });
        });
    }

    private void show(@Nullable List<Releases.Release> releases) {
        progress.setVisibility(View.GONE);
        if (releases == null || releases.isEmpty()) {
            message.setText(releases == null ? R.string.releases_error : R.string.releases_empty);
            tryAgain.setVisibility(releases == null ? View.VISIBLE : View.GONE);
            messageLayout.setVisibility(View.VISIBLE);
            return;
        }
        releasesRv.setAdapter(new ReleasesAdapter(releases));
        releasesRv.setVisibility(View.VISIBLE);
    }

    /**
     * A release's notes in the app's language: the Play Store notes bundled in the app, else (for a version newer
     * than this app) those published in the repo, else the notes written on GitHub.
     */
    private List<String> notes(Releases.Release release, String language) {
        if (release.versionCode != null) {
            List<String> lines = WhatsNew.lines(WhatsNew.bundledNotes(this, release.versionCode));
            if (lines.isEmpty()) {
                try {
                    lines = WhatsNew.lines(get(String.format(Releases.NOTES_URL,
                            Releases.notesLocale(language), release.versionCode)));
                } catch (IOException e) {
                    Log.w(TAG, "Couldn't load the notes of " + release.name, e);
                }
            }
            if (!lines.isEmpty()) return lines;
        }
        return release.gitHubNotes;
    }

    /** The response's text, or null if the server answered with an error. */
    @Nullable
    private String get(String url) throws IOException {
        Request request = new Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .build();
        try (Response response = client.newCall(request).execute()) {
            ResponseBody body = response.body();
            return response.isSuccessful() ? body.string() : null;
        }
    }

    private String installedVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    static void openUrl(Context context, String url) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, url, Toast.LENGTH_LONG).show();
        }
    }

    private static class ReleasesAdapter extends RecyclerView.Adapter<ReleasesAdapter.ViewHolder> {
        private final List<Releases.Release> releases;

        ReleasesAdapter(List<Releases.Release> releases) {
            this.releases = new ArrayList<>(releases);
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.release_item, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Releases.Release release = releases.get(position);
            Context context = holder.itemView.getContext();
            holder.name.setText(release.name);
            holder.installed.setVisibility(release.installed ? View.VISIBLE : View.GONE);
            if (release.published != null) {
                Locale locale = context.getResources().getConfiguration().getLocales().get(0);
                holder.date.setText(Releases.displayDate(release.published, locale, TimeZone.getDefault()));
                holder.date.setVisibility(View.VISIBLE);
            } else {
                holder.date.setVisibility(View.GONE);
            }
            holder.notes.setText(WhatsNew.bullets(release.notes));
            holder.notes.setVisibility(release.notes.isEmpty() ? View.GONE : View.VISIBLE);
            holder.itemView.setOnClickListener(v -> openUrl(context, release.url));
        }

        @Override
        public int getItemCount() {
            return releases.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            final TextView name;
            final TextView installed;
            final TextView date;
            final TextView notes;

            ViewHolder(View view) {
                super(view);
                name = view.findViewById(R.id.releaseName);
                installed = view.findViewById(R.id.releaseInstalled);
                date = view.findViewById(R.id.releaseDate);
                notes = view.findViewById(R.id.releaseNotes);
            }
        }
    }
}
