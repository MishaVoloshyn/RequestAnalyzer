import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public class Main {

    public static void main(String[] args) throws Exception {
        int port = 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", new RequestAnalyzerHandler());

        server.setExecutor(null);
        System.out.println("Server started on http://localhost:" + port);
        System.out.println("Try for example: http://localhost:8080/uk-UA/user/register/123");
        server.start();
    }

    // обработчик запросов
    static class RequestAnalyzerHandler implements HttpHandler {

        private static final Pattern LANG_PATTERN = Pattern.compile("^[a-z]{2}-[A-Z]{2}$");
        private static final Pattern ID_PATTERN = Pattern.compile("^[0-9]+$");

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            URI uri = exchange.getRequestURI();
            String path = uri.getPath();              // напр. "/uk-UA/user/register/123"

            // Разбор пути
            String[] parts = path.split("/");

            String lang = null;
            String controller = null;
            String action = null;
            String id = null;
            String error = null;

            // parts[0] = "" (перед первым /)
            if (parts.length >= 2) lang = parts[1];
            if (parts.length >= 3) controller = parts[2];
            if (parts.length >= 4) action = parts[3];
            if (parts.length >= 5) id = parts[4];

            if (parts.length < 5) {
                error = "Path does not match formalism /lang/Controller/Action/Id (too few segments).";
            } else if (parts.length > 5) {
                error = "Path has extra segments (expected 4 after root).";
            }

            // валидация
            boolean langValid = lang != null && LANG_PATTERN.matcher(lang).matches();
            boolean idValid = id != null && ID_PATTERN.matcher(id).matches();

            String html = buildHtml(path, lang, controller, action, id, langValid, idValid, error);

            byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, bytes.length);

            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }

        private String buildHtml(String path,
                                 String lang,
                                 String controller,
                                 String action,
                                 String id,
                                 boolean langValid,
                                 boolean idValid,
                                 String error) {

            String langStatus = (lang == null) ? "missing"
                    : langValid ? "valid" : "invalid format (expected xx-XX)";
            String idStatus = (id == null) ? "missing"
                    : idValid ? "valid" : "invalid (not a number)";

            return "<!DOCTYPE html>\n" +
                    "<html lang=\"en\">\n" +
                    "<head>\n" +
                    "    <meta charset=\"UTF-8\">\n" +
                    "    <title>Request analyzer</title>\n" +
                    "    <style>\n" +
                    "        body { font-family: Arial, sans-serif; margin: 20px; }\n" +
                    "        table { border-collapse: collapse; margin-top: 10px; }\n" +
                    "        th, td { border: 1px solid #444; padding: 6px 10px; }\n" +
                    "        th { background-color: #eee; }\n" +
                    "        .ok { color: green; }\n" +
                    "        .err { color: red; }\n" +
                    "    </style>\n" +
                    "</head>\n" +
                    "<body>\n" +
                    "    <h1>Request analysis</h1>\n" +
                    "    <p><strong>Raw path:</strong> " + escape(path) + "</p>\n" +
                    (error != null
                            ? "    <p class=\"err\"><strong>Error:</strong> " + escape(error) + "</p>\n"
                            : "") +
                    "    <table>\n" +
                    "        <tr><th>Part</th><th>Value</th><th>Status</th></tr>\n" +
                    "        <tr><td>Language</td><td>" + safe(lang) + "</td><td class=\"" +
                    (langValid ? "ok" : "err") + "\">" + langStatus + "</td></tr>\n" +
                    "        <tr><td>Controller</td><td>" + safe(controller) + "</td><td>not validated</td></tr>\n" +
                    "        <tr><td>Action</td><td>" + safe(action) + "</td><td>not validated</td></tr>\n" +
                    "        <tr><td>Id</td><td>" + safe(id) + "</td><td class=\"" +
                    (idValid ? "ok" : "err") + "\">" + idStatus + "</td></tr>\n" +
                    "    </table>\n" +
                    "    <p>Expected format: <code>/lang/Controller/Action/Id</code>, for example " +
                    "<code>/uk-UA/user/register/123</code>.</p>\n" +
                    "</body>\n" +
                    "</html>";
        }

        private String safe(String s) {
            return (s == null) ? "" : escape(s);
        }

        private String escape(String s) {
            return s.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;");
        }
    }
}
