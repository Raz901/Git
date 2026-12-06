package ro.stanescus.builder;

import android.app.*;
import android.content.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import org.json.*;

public class Main extends Activity {
  final int ink = 0xff173b34, green = 0xff14634f, mint = 0xffd9f3e6;
  LinearLayout root, body;
  TextView status;
  String token = "", repo = "", branch = "", workflow = "";
  ExecutorService worker = Executors.newSingleThreadExecutor();
  Handler timer = new Handler(Looper.getMainLooper());
  int epoch;

  int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  void bg(View v, int color) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(dp(18));
    v.setBackground(g);
  }

  <T extends View> T add(LinearLayout l, T v) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.bottomMargin = dp(9);
    l.addView(v, p);
    return v;
  }

  TextView label(LinearLayout l, String s, int size) {
    TextView t = add(l, new TextView(this));
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(ink);
    if (size >= 20) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    return t;
  }

  void button(LinearLayout l, String s, boolean primary, Runnable r) {
    Button b = add(l, new Button(this));
    b.setAllCaps(false);
    b.setText(s);
    b.setTextColor(primary ? -1 : ink);
    bg(b, primary ? green : mint);
    b.setPadding(dp(12), dp(12), dp(12), dp(12));
    b.setOnClickListener(v -> r.run());
  }

  LinearLayout card() {
    LinearLayout c = add(body, new LinearLayout(this));
    c.setOrientation(1);
    bg(c, -1);
    c.setPadding(dp(16), dp(16), dp(16), dp(8));
    return c;
  }

  EditText field(LinearLayout l, String hint, String value) {
    EditText e = add(l, new EditText(this));
    e.setSingleLine();
    e.setHint(hint);
    e.setText(value);
    e.setTextColor(ink);
    return e;
  }

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    ScrollView scroll = new ScrollView(this);
    scroll.setBackgroundColor(0xfff2f7f4);
    root = new LinearLayout(this);
    root.setOrientation(1);
    scroll.addView(root);
    scroll.setOnApplyWindowInsetsListener(
        (v, i) -> {
          v.setPadding(
              i.getSystemWindowInsetLeft(),
              i.getSystemWindowInsetTop(),
              i.getSystemWindowInsetRight(),
              i.getSystemWindowInsetBottom());
          return i;
        });
    scroll.addOnLayoutChangeListener(
        (v, x, y, r, d, a, f, g, h) -> {
          int p = Math.max(dp(18), (r - x - dp(660)) / 2);
          root.setPadding(p, dp(24), p, dp(24));
        });
    setContentView(scroll);
    label(root, "GITHUB   /   ACTIONS", 12);
    label(root, "Răzvan Builder", 30);
    status = label(root, "", 15);
    body = add(root, new LinearLayout(this));
    body.setOrientation(1);
    login();
  }

  void page(String s) {
    epoch++;
    timer.removeCallbacksAndMessages(null);
    body.removeAllViews();
    status.setText(s);
    ((ScrollView) root.getParent()).scrollTo(0, 0);
  }

  void web(String url) {
    if (url.startsWith("https://github.com/"))
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
  }

  void login() {
    page("Conectare");
    token = "";
    repo = "";
    workflow = "";
    LinearLayout c = card();
    label(c, "Acces la proiecte", 21);
    label(
        c,
        "Alege doar proiectele dorite. Acordă acces de citire și scriere la Actions. Tokenul rămâne"
            + " în memorie până la deconectare sau închiderea procesului.",
        15);
    EditText t = field(c, "Token GitHub", "");
    t.setInputType(129);
    t.setSaveEnabled(false);
    t.setImportantForAutofill(2);
    button(
        c,
        "Conectează-te",
        true,
        () -> {
          token = t.getText().toString().trim();
          if (token.isEmpty()) {
            t.setError("Introdu tokenul");
            return;
          }
          t.setText("");
          projects(1);
        });
    button(
        c,
        "Creează token pe GitHub ↗",
        false,
        () -> web("https://github.com/settings/personal-access-tokens/new"));
  }

  interface Done {
    void accept(String s) throws Exception;
  }

  void api(String path, String post, Done done) {
    int id = epoch;
    String key = token;
    status.setText("Se conectează la GitHub…");
    worker.execute(
        () -> {
          try {
            HttpURLConnection c =
                (HttpURLConnection) new URL("https://api.github.com" + path).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(12000);
            c.setReadTimeout(25000);
            c.setRequestProperty("Authorization", "Bearer " + key);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", "RazvanBuilder");
            if (post != null) {
              c.setRequestMethod("POST");
              c.setRequestProperty("Content-Type", "application/json");
              c.setDoOutput(true);
              try (OutputStream o = c.getOutputStream()) {
                o.write(post.getBytes("UTF-8"));
              }
            }
            int code = c.getResponseCode();
            if (code < 200 || code >= 300)
              throw new IOException(
                  "GitHub "
                      + code
                      + " • "
                      + (code == 401
                          ? "Verifică tokenul."
                          : code == 422
                              ? "Verifică ramura, parametrii și workflow_dispatch."
                              : "Verifică accesul la Actions și proiect."));
            StringBuilder sb = new StringBuilder();
            try (BufferedReader in =
                new BufferedReader(new InputStreamReader(c.getInputStream()))) {
              String line;
              while ((line = in.readLine()) != null) sb.append(line);
            }
            runOnUiThread(
                () -> {
                  if (id != epoch) return;
                  try {
                    done.accept(sb.toString());
                  } catch (Exception e) {
                    status.setText("Răspuns neașteptat de la GitHub.");
                  }
                });
          } catch (Exception e) {
            runOnUiThread(
                () -> {
                  if (id == epoch) status.setText(e.getMessage());
                });
          }
        });
  }

  void projects(int n) {
    repo = "";
    workflow = "";
    page("Proiecte");
    button(body, "Deconectare", false, this::login);
    button(body, "Reîncarcă proiectele", false, () -> projects(n));
    api(
        "/user/repos?sort=pushed&per_page=50&page=" + n,
        null,
        s -> {
          JSONArray a = new JSONArray(s);
          status.setText("Proiecte • pagina " + n);
          if (a.length() == 0) label(body, "Niciun proiect disponibil.", 16);
          for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            String name = o.getString("full_name");
            button(
                body,
                name,
                true,
                () -> {
                  repo = name;
                  branch = o.optString("default_branch", "main");
                  flows();
                });
          }
          if (n > 1) button(body, "Pagina precedentă", false, () -> projects(n - 1));
          if (a.length() == 50) button(body, "Pagina următoare", false, () -> projects(n + 1));
        });
  }

  String base() {
    return "/repos/" + repo + "/actions/";
  }

  void flows() {
    workflow = "";
    page(repo);
    button(body, "‹  Proiecte", false, () -> projects(1));
    label(body, repo, 22);
    button(body, "Istoric proiect ↗", false, () -> web("https://github.com/" + repo + "/actions"));
    api(
        base() + "workflows?per_page=100",
        null,
        s -> {
          JSONArray a = new JSONObject(s).getJSONArray("workflows");
          status.setText("Fluxuri GitHub Actions");
          if (a.length() == 0) label(body, "Proiectul nu are fluxuri de compilare.", 16);
          for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            String w = o.getString("id"), title = o.getString("name");
            button(
                body,
                title,
                true,
                () -> {
                  workflow = w;
                  detail(title);
                });
          }
        });
  }

  void detail(String title) {
    page(repo);
    button(body, "‹  Fluxuri", false, this::flows);
    LinearLayout c = card();
    label(c, title, 21);
    label(c, "Ramură sau etichetă", 14);
    EditText ref = field(c, "main", branch);
    EditText args = field(c, "Parametri JSON (opțional)", "");
    String path = base() + "workflows/" + workflow;
    LinearLayout history = new LinearLayout(this);
    history.setOrientation(1);
    button(
        c,
        "Pornește fluxul",
        true,
        () -> {
          try {
            String b = ref.getText().toString().trim();
            if (b.isEmpty()) {
              ref.setError("Introdu ramura");
              return;
            }
            JSONObject j = new JSONObject().put("ref", b);
            String v = args.getText().toString().trim();
            if (!v.isEmpty()) j.put("inputs", new JSONObject(v));
            new AlertDialog.Builder(this)
                .setTitle("Pornești fluxul?")
                .setMessage(
                    repo
                        + " • "
                        + b
                        + "\n"
                        + title
                        + "\nSe vor executa toți pașii definiți în proiect.")
                .setNegativeButton("Renunță", null)
                .setPositiveButton(
                    "Pornește",
                    (d, i) -> {
                      branch = b;
                      epoch++;
                      timer.removeCallbacksAndMessages(null);
                      api(
                          path + "/dispatches",
                          j.toString(),
                          s -> {
                            status.setText("Cerere acceptată de GitHub");
                            timer.postDelayed(() -> runs(path, history, 6), 3000);
                          });
                    })
                .show();
          } catch (Exception e) {
            args.setError("Introdu un obiect JSON valid");
          }
        });
    button(
        c,
        "Actualizează istoricul",
        false,
        () -> {
          epoch++;
          timer.removeCallbacksAndMessages(null);
          runs(path, history, 0);
        });
    label(body, "Ultimele rulări", 21);
    add(body, history);
    runs(path, history, 0);
  }

  void runs(String path, LinearLayout l, int retry) {
    api(
        path + "/runs?per_page=15",
        null,
        s -> {
          JSONArray a = new JSONObject(s).getJSONArray("workflow_runs");
          l.removeAllViews();
          status.setText(repo);
          boolean active = false;
          if (a.length() == 0) label(l, "Nu există rulări încă.", 15);
          for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            String url = o.getString("html_url"),
                state = o.isNull("conclusion") ? o.getString("status") : o.getString("conclusion");
            active |= o.isNull("conclusion");
            button(
                l,
                "#"
                    + o.getInt("run_number")
                    + "   •   "
                    + state
                    + "   •   "
                    + o.optString("head_branch")
                    + "\n"
                    + o.optString("created_at").replace("T", " ").replace("Z", " UTC")
                    + "\nJurnal și fișiere ↗",
                state.equals("success"),
                () -> web(url));
          }
          if (active || retry > 0) timer.postDelayed(() -> runs(path, l, retry - 1), 12000);
        });
  }

  public void onBackPressed() {
    if (!workflow.isEmpty()) flows();
    else if (!repo.isEmpty()) projects(1);
    else if (!token.isEmpty()) login();
    else super.onBackPressed();
  }

  protected void onDestroy() {
    epoch++;
    timer.removeCallbacksAndMessages(null);
    worker.shutdownNow();
    super.onDestroy();
  }
}
