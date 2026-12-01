import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.io.FileInputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

/** CI test server: serves a folder over https on 127.0.0.1:443 with the key in a PKCS12 file. Usage: java HttpsServe.java <folder> <pfx> <password> */
public class HttpsServe {
    public static void main(String[] a) throws Exception {
        var root = Path.of(a[0]).toAbsolutePath();
        var ks = KeyStore.getInstance("PKCS12");
        try (var in = new FileInputStream(a[1])) { ks.load(in, a[2].toCharArray()); }
        var kmf = KeyManagerFactory.getInstance("SunX509");
        kmf.init(ks, a[2].toCharArray());
        var ctx = SSLContext.getInstance("TLS");
        ctx.init(kmf.getKeyManagers(), null, null);
        var server = HttpsServer.create(new InetSocketAddress("127.0.0.1", 443), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(ctx));
        server.createContext("/", ex -> {
            var rel = ex.getRequestURI().getPath().replaceFirst("^/", "");
            var f = root.resolve(rel).normalize();
            System.out.println(ex.getRequestMethod() + " /" + rel);
            if (!f.startsWith(root) || !Files.isRegularFile(f)) { ex.sendResponseHeaders(404, -1); ex.close(); return; }
            ex.sendResponseHeaders(200, Files.size(f));
            try (var out = ex.getResponseBody()) { Files.copy(f, out); }
        });
        server.start();
        System.out.println("serving " + root + " on https://127.0.0.1:443");
    }
}
