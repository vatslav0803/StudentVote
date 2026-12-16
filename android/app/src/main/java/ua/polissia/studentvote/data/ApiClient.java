package ua.polissia.studentvote.data;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Клієнт REST API сервера StudentVote. Запити виконуються у фоновому потоці,
 * результат повертається в головний потік.
 */
public class ApiClient {
    public interface Callback<T> {
        void onSuccess(T result);
        void onError(ApiException error);
    }

    private interface Parser<T> {
        T parse(byte[] body) throws Exception;
    }

    private static final ExecutorService IO = Executors.newFixedThreadPool(4);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Session session;

    public ApiClient(Session session) {
        this.session = session;
    }

    public void getObject(String path, Callback<JSONObject> cb) {
        run("GET", path, null, b -> new JSONObject(text(b)), cb);
    }

    public void getArray(String path, Callback<JSONArray> cb) {
        run("GET", path, null, b -> new JSONArray(text(b)), cb);
    }

    public void post(String path, JSONObject body, Callback<JSONObject> cb) {
        run("POST", path, body, b -> b.length == 0 ? new JSONObject() : new JSONObject(text(b)), cb);
    }

    public void put(String path, JSONObject body, Callback<JSONObject> cb) {
        run("PUT", path, body, b -> b.length == 0 ? new JSONObject() : new JSONObject(text(b)), cb);
    }

    public void delete(String path, Callback<JSONObject> cb) {
        run("DELETE", path, null, b -> new JSONObject(), cb);
    }

    public void download(String path, Callback<byte[]> cb) {
        run("GET", path, null, b -> b, cb);
    }

    private <T> void run(String method, String path, JSONObject body, Parser<T> parser, Callback<T> cb) {
        IO.execute(() -> {
            try {
                byte[] raw = execute(method, path, body);
                T result = parser.parse(raw);
                main.post(() -> cb.onSuccess(result));
            } catch (ApiException e) {
                main.post(() -> cb.onError(e));
            } catch (Exception e) {
                ApiException ex = new ApiException(0, "PARSE", "Некоректна відповідь сервера");
                main.post(() -> cb.onError(ex));
            }
        });
    }

    private byte[] execute(String method, String path, JSONObject body) throws ApiException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(session.getBaseUrl() + (path.startsWith("/") ? path.substring(1) : path));
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(20_000);
            conn.setRequestProperty("Accept", "application/json, */*");
            String token = session.getToken();
            if (token != null) conn.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = conn.getResponseCode();
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            byte[] bytes = is == null ? new byte[0] : readAll(is);
            if (code >= 400) {
                String errCode = "HTTP_" + code;
                String message = "Помилка сервера (" + code + ")";
                try {
                    JSONObject err = new JSONObject(text(bytes));
                    errCode = err.optString("code", errCode);
                    message = err.optString("message", message);
                } catch (Exception ignored) {
                    // відповідь не у форматі JSON
                }
                throw new ApiException(code, errCode, message);
            }
            return bytes;
        } catch (IOException e) {
            throw new ApiException(0, "NETWORK", "Немає з'єднання з сервером. Перевірте адресу сервера та Інтернет.");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static byte[] readAll(InputStream is) throws IOException {
        try (InputStream in = is; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static String text(byte[] b) {
        return new String(b, StandardCharsets.UTF_8);
    }
}
