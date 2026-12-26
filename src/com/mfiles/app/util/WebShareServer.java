package com.mfiles.app.util;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Environment;
import com.mfiles.app.model.FileCategory;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Advanced pure-Java HTTP/1.1 WebShare server supporting files, full folder browsing,
 * on-the-fly folder ZIP downloads, browser file uploads, inline preview, search filter,
 * and optional password protection.
 */
public class WebShareServer {
    private static WebShareServer activeServer;
    private ServerSocket serverSocket;
    private volatile boolean running = false;
    private final List<File> sharedItems;
    private final String password;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private int port = 8888;

    public static void stopActive() {
        if (activeServer != null) {
            activeServer.stop();
            activeServer = null;
        }
    }

    public static WebShareServer getActive() {
        return (activeServer != null && activeServer.running) ? activeServer : null;
    }

    public WebShareServer(List<File> items) {
        this(items, "");
    }

    public WebShareServer(List<File> items, String password) {
        this.sharedItems = items;
        this.password = password != null ? password.trim() : "";
    }

    public String getPassword() {
        return password;
    }

    public String start(Context ctx) throws IOException {
        stopActive();
        for (int p = 8888; p < 8920; p++) {
            try {
                serverSocket = new ServerSocket(p, 50, InetAddress.getByName("0.0.0.0"));
                port = p;
                break;
            } catch (IOException ignored) {
            }
        }
        if (serverSocket == null) throw new IOException("No free port available");
        running = true;
        activeServer = this;

        pool.execute(() -> {
            while (running && !serverSocket.isClosed()) {
                try {
                    Socket client = serverSocket.accept();
                    pool.execute(() -> handleClient(client));
                } catch (IOException ignored) {
                }
            }
        });

        return "http://" + getLocalIpAddress(ctx) + ":" + port;
    }

    public void stop() {
        running = false;
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (IOException ignored) {
        }
        pool.shutdownNow();
    }

    private void handleClient(Socket socket) {
        try (Socket s = socket;
             InputStream rawIn = new BufferedInputStream(s.getInputStream());
             OutputStream out = s.getOutputStream()) {

            String requestLine = readLine(rawIn);
            if (requestLine == null || requestLine.isEmpty()) return;
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) return;
            String method = parts[0].toUpperCase(Locale.ROOT);
            String fullTarget = parts[1];

            String cookieHeader = "";
            String contentType = "";
            long contentLength = 0L;
            String line;
            while ((line = readLine(rawIn)) != null && !line.isEmpty()) {
                String lower = line.toLowerCase(Locale.ROOT);
                if (lower.startsWith("cookie:")) cookieHeader = line.substring(7).trim();
                else if (lower.startsWith("content-type:")) contentType = line.substring(13).trim();
                else if (lower.startsWith("content-length:")) {
                    try { contentLength = Long.parseLong(line.substring(15).trim()); } catch (Exception ignored) {}
                }
            }

            String path = fullTarget;
            String query = "";
            int qIdx = fullTarget.indexOf('?');
            if (qIdx >= 0) {
                path = fullTarget.substring(0, qIdx);
                query = fullTarget.substring(qIdx + 1);
            }

            String pwParam = getQueryParam(query, "pw");
            boolean setCookie = false;
            if (!password.isEmpty()) {
                boolean cookieOk = cookieHeader.contains("mfiles_pw=" + password);
                boolean queryOk = password.equals(pwParam);
                if (!cookieOk && !queryOk) {
                    sendLoginPage(out, pwParam != null);
                    return;
                }
                if (queryOk && !cookieOk) setCookie = true;
            }

            if ("POST".equals(method) && path.startsWith("/upload")) {
                handleUpload(rawIn, out, contentType, contentLength);
                return;
            }

            String sub = getQueryParam(query, "sub");
            if (path.startsWith("/download/")) {
                int idx = parseIndex(path.substring("/download/".length()));
                File target = resolveTarget(idx, sub);
                if (target != null && target.exists() && target.isFile()) {
                    sendFile(out, target, true);
                } else {
                    sendNotFound(out);
                }
            } else if (path.startsWith("/preview/")) {
                int idx = parseIndex(path.substring("/preview/".length()));
                File target = resolveTarget(idx, sub);
                if (target != null && target.exists() && target.isFile()) {
                    sendFile(out, target, false);
                } else {
                    sendNotFound(out);
                }
            } else if (path.startsWith("/zip/")) {
                int idx = parseIndex(path.substring("/zip/".length()));
                File target = resolveTarget(idx, sub);
                if (target != null && target.exists() && target.isDirectory()) {
                    sendFolderZip(out, target);
                } else {
                    sendNotFound(out);
                }
            } else if (path.startsWith("/browse/")) {
                int idx = parseIndex(path.substring("/browse/".length()));
                File root = (idx >= 0 && idx < sharedItems.size()) ? sharedItems.get(idx) : null;
                File target = resolveTarget(idx, sub);
                if (root != null && target != null && target.exists() && target.isDirectory()) {
                    sendFolderPage(out, idx, root, target, sub != null ? sub : "", setCookie);
                } else {
                    sendNotFound(out);
                }
            } else {
                sendIndexPage(out, setCookie);
            }
        } catch (Exception ignored) {
        }
    }

    private void handleUpload(InputStream in, OutputStream out, String contentType, long contentLength) throws IOException {
        if (contentLength <= 0 || !contentType.contains("boundary=")) {
            sendRedirect(out, "/");
            return;
        }
        String boundary = "--" + contentType.substring(contentType.indexOf("boundary=") + 9).split(";")[0].trim();
        byte[] body = readExactBytes(in, (int) Math.min(contentLength, 64L * 1024L * 1024L));
        String str = new String(body, StandardCharsets.ISO_8859_1);
        int fnIdx = str.indexOf("filename=\"");
        if (fnIdx < 0) {
            sendRedirect(out, "/");
            return;
        }
        int fnEnd = str.indexOf('"', fnIdx + 10);
        String filename = new File(str.substring(fnIdx + 10, fnEnd)).getName();
        int hdrEnd = str.indexOf("\r\n\r\n", fnEnd);
        int dataEnd = str.lastIndexOf("\r\n" + boundary);
        if (hdrEnd > 0 && dataEnd > hdrEnd + 4 && !filename.isEmpty()) {
            int start = hdrEnd + 4;
            File dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (dlDir == null) dlDir = Environment.getExternalStorageDirectory();
            if (!dlDir.exists()) dlDir.mkdirs();
            File dest = FileUtils.resolveConflict(new File(dlDir, filename));
            try (FileOutputStream fos = new FileOutputStream(dest)) {
                fos.write(body, start, dataEnd - start);
            }
        }
        sendRedirect(out, "/");
    }

    private byte[] readExactBytes(InputStream in, int len) throws IOException {
        byte[] buf = new byte[len];
        int off = 0;
        while (off < len) {
            int n = in.read(buf, off, len - off);
            if (n < 0) break;
            off += n;
        }
        return buf;
    }

    private String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') baos.write(b);
        }
        if (b == -1 && baos.size() == 0) return null;
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    private int parseIndex(String s) {
        try {
            return Integer.parseInt(URLDecoder.decode(s, "UTF-8"));
        } catch (Exception e) {
            return -1;
        }
    }

    private File resolveTarget(int idx, String sub) {
        if (idx < 0 || idx >= sharedItems.size()) return null;
        File base = sharedItems.get(idx);
        if (sub == null || sub.isEmpty()) return base;
        try {
            File target = new File(base, sub).getCanonicalFile();
            File baseCanon = base.getCanonicalFile();
            String basePath = baseCanon.getAbsolutePath();
            String targetPath = target.getAbsolutePath();
            if (targetPath.equals(basePath) || targetPath.startsWith(basePath + File.separator)) {
                return target;
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    private String getQueryParam(String query, String key) {
        if (query == null || query.isEmpty()) return null;
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                try {
                    String k = URLDecoder.decode(pair.substring(0, eq), "UTF-8");
                    if (key.equals(k)) {
                        return URLDecoder.decode(pair.substring(eq + 1), "UTF-8");
                    }
                } catch (Exception ignored) {
                }
            }
        }
        return null;
    }

    private void sendLoginPage(OutputStream out, boolean wrong) throws IOException {
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html><head><meta charset='utf-8'>")
            .append("<meta name='viewport' content='width=device-width,initial-scale=1'>")
            .append("<title>M Files — WebShare Lock</title>")
            .append("<style>body{font-family:system-ui,sans-serif;background:#0f131c;color:#f1f5f9;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:20px;}")
            .append(".box{background:#1e2433;padding:28px;border-radius:20px;max-width:360px;width:100%;text-align:center;}")
            .append("input{width:100%;box-sizing:border-box;padding:12px;border-radius:12px;border:1px solid #334155;background:#0f131c;color:#fff;margin:14px 0;font-size:15px;}")
            .append("button{width:100%;padding:12px;border-radius:12px;border:none;background:#4f46e5;color:#fff;font-size:15px;font-weight:700;cursor:pointer;}")
            .append(".err{color:#fb7185;font-size:13px;margin-bottom:8px;}</style></head><body><div class='box'>")
            .append("<h2 style='margin:0 0 6px;color:#818cf8;'>🔒 WebShare Protected</h2>")
            .append("<div style='color:#94a3b8;font-size:13px;'>Enter the Wi-Fi Share password</div>")
            .append(wrong ? "<div class='err'>Incorrect password</div>" : "")
            .append("<form method='GET' action='/'><input type='password' name='pw' placeholder='Password' autofocus required>")
            .append("<button type='submit'>Unlock Files</button></form></div></body></html>");
        sendHtml(out, html.toString(), false);
    }

    private void sendIndexPage(OutputStream out, boolean setCookie) throws IOException {
        StringBuilder html = new StringBuilder();
        html.append(htmlHead("M Files — WebShare"))
            .append("<div class='hdr'>📡 M Files — Wi-Fi Share</div>")
            .append("<div class='sub'>").append(sharedItems.size()).append(" shared item(s) • Files, Folders, Preview &amp; Upload</div>")
            .append("<form class='upbox' method='POST' action='/upload' enctype='multipart/form-data'>")
            .append("<input type='file' name='file' required><button class='btn' type='submit'>⬆ Upload to Phone</button></form>")
            .append("<input id='q' class='search' placeholder='Search shared files & folders...' oninput='filterList()'>");

        for (int i = 0; i < sharedItems.size(); i++) {
            File f = sharedItems.get(i);
            html.append("<div class='card item'><div><div class='name'>")
                .append(f.isDirectory() ? "📁 " : "📄 ").append(escapeHtml(f.getName())).append("</div>")
                .append("<div class='meta'>").append(f.isDirectory() ? "Full Folder" : FileUtils.formatSize(f.length())).append("</div></div><div class='acts'>");
            if (f.isDirectory()) {
                html.append("<a class='btn' href='/browse/").append(i).append("'>Open</a>")
                    .append("<a class='btn sec' href='/zip/").append(i).append("'>ZIP</a>");
            } else {
                html.append("<a class='btn sec' target='_blank' href='/preview/").append(i).append("'>Preview</a>")
                    .append("<a class='btn' href='/download/").append(i).append("'>Download</a>");
            }
            html.append("</div></div>");
        }
        html.append(filterScript()).append("</div></body></html>");
        sendHtml(out, html.toString(), setCookie);
    }

    private void sendFolderPage(OutputStream out, int idx, File root, File dir, String sub, boolean setCookie) throws IOException {
        String encSub = URLEncoder.encode(sub, "UTF-8");
        StringBuilder html = new StringBuilder();
        html.append(htmlHead(root.getName()))
            .append("<div class='hdr'>📁 ").append(escapeHtml(dir.getName())).append("</div>")
            .append("<div class='sub'><a class='lnk' href='/'>Home</a>");
        if (!sub.isEmpty()) {
            int lastSlash = sub.lastIndexOf('/');
            String parentSub = lastSlash > 0 ? sub.substring(0, lastSlash) : "";
            html.append(" • <a class='lnk' href='/browse/").append(idx)
                .append(parentSub.isEmpty() ? "" : "?sub=" + URLEncoder.encode(parentSub, "UTF-8"))
                .append("'>⬆ Up</a>");
        }
        html.append(" • <a class='lnk' href='/zip/").append(idx)
            .append(sub.isEmpty() ? "" : "?sub=" + encSub).append("'>⬇ Download Folder ZIP</a></div>")
            .append("<input id='q' class='search' placeholder='Filter this folder...' oninput='filterList()'>");

        File[] children = dir.listFiles();
        if (children != null) {
            for (File child : children) {
                if (child.isHidden()) continue;
                String childSub = sub.isEmpty() ? child.getName() : (sub + "/" + child.getName());
                String encChild = URLEncoder.encode(childSub, "UTF-8");
                html.append("<div class='card item'><div><div class='name'>")
                    .append(child.isDirectory() ? "📁 " : "📄 ").append(escapeHtml(child.getName())).append("</div>")
                    .append("<div class='meta'>").append(child.isDirectory() ? "Folder" : FileUtils.formatSize(child.length())).append("</div></div><div class='acts'>");
                if (child.isDirectory()) {
                    html.append("<a class='btn' href='/browse/").append(idx).append("?sub=").append(encChild).append("'>Open</a>")
                        .append("<a class='btn sec' href='/zip/").append(idx).append("?sub=").append(encChild).append("'>ZIP</a>");
                } else {
                    html.append("<a class='btn sec' target='_blank' href='/preview/").append(idx).append("?sub=").append(encChild).append("'>Preview</a>")
                        .append("<a class='btn' href='/download/").append(idx).append("?sub=").append(encChild).append("'>Download</a>");
                }
                html.append("</div></div>");
            }
        }
        html.append(filterScript()).append("</div></body></html>");
        sendHtml(out, html.toString(), setCookie);
    }

    private String filterScript() {
        return "<script>function filterList(){var q=document.getElementById('q').value.toLowerCase();"
                + "document.querySelectorAll('.item').forEach(function(el){"
                + "el.style.display=el.innerText.toLowerCase().includes(q)?'flex':'none';});}</script>";
    }

    private String htmlHead(String title) {
        return "<!DOCTYPE html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<title>" + escapeHtml(title) + "</title>"
                + "<style>body{font-family:system-ui,sans-serif;background:#0f131c;color:#f1f5f9;margin:0;padding:20px;}"
                + ".wrap{max-width:700px;margin:0 auto;}.hdr{font-size:22px;font-weight:700;margin-bottom:6px;color:#818cf8;}"
                + ".sub{color:#94a3b8;font-size:13px;margin-bottom:16px;}.lnk{color:#38bdf8;text-decoration:none;font-weight:600;}"
                + ".upbox{background:#161b26;border:1px dashed #334155;border-radius:16px;padding:12px 14px;margin-bottom:12px;display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap;}"
                + ".search{width:100%;box-sizing:border-box;padding:11px 14px;border-radius:14px;border:1px solid #2a3244;background:#161b26;color:#f1f5f9;margin-bottom:14px;font-size:14px;}"
                + ".card{background:#1e2433;border-radius:16px;padding:14px 16px;margin-bottom:10px;display:flex;align-items:center;justify-content:space-between;gap:10px;}"
                + ".name{font-weight:600;word-break:break-all;}.meta{font-size:12px;color:#94a3b8;margin-top:3px;}"
                + ".acts{display:flex;gap:8px;}.btn{background:#4f46e5;color:#fff;text-decoration:none;border:none;cursor:pointer;padding:9px 14px;border-radius:12px;font-size:13px;font-weight:600;white-space:nowrap;}"
                + ".btn.sec{background:#0284c7;}</style></head><body><div class='wrap'>";
    }

    private void sendRedirect(OutputStream out, String loc) throws IOException {
        String header = "HTTP/1.1 303 See Other\r\nLocation: " + loc + "\r\nConnection: close\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }

    private void sendHtml(OutputStream out, String html, boolean setCookie) throws IOException {
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        String cookieLine = setCookie ? ("Set-Cookie: mfiles_pw=" + password + "; Path=/\r\n") : "";
        String header = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n"
                + cookieLine
                + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }

    private void sendFile(OutputStream out, File file, boolean attachment) throws IOException {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        String ext = dot > 0 ? name.substring(dot + 1) : "";
        String mime = attachment ? "application/octet-stream" : FileCategory.getMimeType(ext);
        String disp = attachment ? ("Content-Disposition: attachment; filename=\"" + name.replace("\"", "_") + "\"\r\n") : "";
        String header = "HTTP/1.1 200 OK\r\n"
                + "Content-Type: " + mime + "\r\n"
                + disp
                + "Content-Length: " + file.length() + "\r\n"
                + "Connection: close\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.US_ASCII));
        byte[] buf = new byte[32768];
        try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(file))) {
            int len;
            while ((len = bis.read(buf)) > 0) out.write(buf, 0, len);
        }
        out.flush();
    }

    private void sendFolderZip(OutputStream out, File dir) throws IOException {
        String header = "HTTP/1.1 200 OK\r\n"
                + "Content-Type: application/zip\r\n"
                + "Content-Disposition: attachment; filename=\"" + dir.getName().replace("\"", "_") + ".zip\"\r\n"
                + "Connection: close\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.US_ASCII));
        try (ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(out))) {
            zipRecursive(dir, dir.getName(), zos);
            zos.finish();
        }
        out.flush();
    }

    private void zipRecursive(File file, String entryName, ZipOutputStream zos) throws IOException {
        if (file.isHidden()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File ch : children) {
                    zipRecursive(ch, entryName + "/" + ch.getName(), zos);
                }
            }
        } else {
            zos.putNextEntry(new ZipEntry(entryName));
            byte[] buf = new byte[16384];
            try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(file))) {
                int len;
                while ((len = bis.read(buf)) > 0) zos.write(buf, 0, len);
            }
            zos.closeEntry();
        }
    }

    private void sendNotFound(OutputStream out) throws IOException {
        byte[] body = "404 Not Found".getBytes(StandardCharsets.UTF_8);
        String header = "HTTP/1.1 404 Not Found\r\nContent-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }

    private String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private String getLocalIpAddress(Context ctx) {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                int ip = wm.getConnectionInfo().getIpAddress();
                if (ip != 0) {
                    return String.format(Locale.US, "%d.%d.%d.%d",
                            (ip & 0xff), (ip >> 8 & 0xff), (ip >> 16 & 0xff), (ip >> 24 & 0xff));
                }
            }
        } catch (Exception ignored) {
        }
        String fallback = null;
        try {
            for (NetworkInterface intf : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String name = intf.getName().toLowerCase(Locale.ROOT);
                for (InetAddress addr : Collections.list(intf.getInetAddresses())) {
                    if (!addr.isLoopbackAddress() && addr instanceof Inet4Address) {
                        String host = addr.getHostAddress();
                        if (name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("eth")) {
                            return host;
                        }
                        if (fallback == null && !name.startsWith("rmnet") && !name.startsWith("tun")) {
                            fallback = host;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return fallback != null ? fallback : "127.0.0.1";
    }
}
