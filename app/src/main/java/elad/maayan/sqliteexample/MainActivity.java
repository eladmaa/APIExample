package elad.maayan.sqliteexample;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private static final String PREFS_NAME = "AppPrefs";
    private static final String TOKEN_KEY = "JWT_TOKEN";

    private TextView tvStudents;

    private static final String USERNAME = "teacher";
    private static final String PASSWORD = "password123";

    private OkHttpClient client;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        tvStudents = findViewById(R.id.tvStudents);

        client = new OkHttpClient();

        String token = getToken();
        if (token == null) {
            loginAndFetchStudents();
        } else {
            Log.d(TAG, "Using saved JWT: " + token);
            fetchStudentsWithToken(token);
        }
    }

    // --- Login אוטומטי דרך JSON ---
    private void loginAndFetchStudents() {
        try {
            JSONObject user = new JSONObject();
            user.put("username", USERNAME);
            user.put("password", PASSWORD);

            MediaType JSON = MediaType.parse("application/json; charset=utf-8");
            RequestBody body = RequestBody.create(user.toString(), JSON);

            Request request = new Request.Builder()
                    .url("http://10.0.2.2:3001/login")
                    .post(body)
                    .build();

            new Thread(() -> {
                try {
                    Response response = client.newCall(request).execute();
                    if (response.isSuccessful() && response.body() != null) {
                        String resp = response.body().string();
                        JSONObject obj = new JSONObject(resp);
                        String token = obj.getString("token");

                        saveToken(token);
                        Log.d(TAG, "Login successful. JWT saved: " + token);

                        fetchStudentsWithToken(token);

                    } else {
                        Log.e(TAG, "Login failed: " + response.code() + " " + response.message());
                    }
                } catch (IOException e) {
                    Log.e(TAG, "Network error during login: " + e.getMessage(), e);
                } catch (Exception e) {
                    Log.e(TAG, "JSON parse error: " + e.getMessage(), e);
                }
            }).start();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // --- Fetch students with JWT ---
    private void fetchStudentsWithToken(String jwt) {
        Request request = new Request.Builder()
                .url("http://10.0.2.2:3001/students")
                .addHeader("Authorization", "Bearer " + jwt)
                .build();

        new Thread(() -> {
            try {
                Response response = client.newCall(request).execute();

                if (response.code() == 403) {
                    Log.w(TAG, "JWT expired or invalid, re-logging in");
                    loginAndFetchStudents(); // פג תוקף → login מחדש
                    return;
                }

                if (response.isSuccessful() && response.body() != null) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "JSON from server: " + jsonData);
                    parseStudentsJson(jsonData);
                } else {
                    Log.e(TAG, "Server error: " + response.code() + " " + response.message());
                }

            } catch (IOException e) {
                Log.e(TAG, "Network error: " + e.getMessage(), e);
            }
        }).start();
    }

    // --- JSON parsing ---
    private void parseStudentsJson(String jsonData) {
        try {
            JSONObject jsonObject = new JSONObject(jsonData);
            JSONArray columns = jsonObject.getJSONArray("columns");
            JSONArray rows = jsonObject.getJSONArray("rows");

            final StringBuilder sb = new StringBuilder();

            for (int i = 0; i < rows.length(); i++) {
                JSONObject student = rows.getJSONObject(i);
                for (int j = 0; j < columns.length(); j++) {
                    String colName = columns.getString(j);
                    sb.append(colName).append(": ").append(student.get(colName)).append(", ");
                }
                if (sb.length() > 2) sb.setLength(sb.length() - 2);
                sb.append("\n");
            }

            runOnUiThread(() -> tvStudents.setText(sb.toString()));

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // --- Save JWT ---
    private void saveToken(String token) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit().putString(TOKEN_KEY, token).apply();
    }

    // --- Get JWT ---
    private String getToken() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getString(TOKEN_KEY, null);
    }
}
