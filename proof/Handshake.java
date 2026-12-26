import java.io.FileInputStream;
import java.io.InputStream;
import java.net.Socket;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Instant;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;

// One TLS handshake with the JDK only: trust the given CA file, check the name, print what happens.
// Arguments: host port name-to-verify ca-file
public class Handshake {
    public static void main(String[] a) throws Exception {
        KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
        ks.load(null, null);
        try (InputStream in = new FileInputStream(a[3])) {
            int i = 0;
            for (Certificate c : CertificateFactory.getInstance("X.509").generateCertificates(in)) {
                ks.setCertificateEntry("ca" + (i++), c);
            }
        }
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(ks);
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(null, tmf.getTrustManagers(), null);

        Exception last = null;
        for (int attempt = 0; attempt < 60; attempt++) {
            try (Socket plain = new Socket(a[0], Integer.parseInt(a[1]));
                SSLSocket s = (SSLSocket) ctx.getSocketFactory().createSocket(plain, a[2], Integer.parseInt(a[1]), true)) {
                SSLParameters p = s.getSSLParameters();
                p.setEndpointIdentificationAlgorithm("HTTPS");
                s.setSSLParameters(p);
                s.startHandshake();
                X509Certificate c = (X509Certificate) s.getSession().getPeerCertificates()[0];
                System.out.println("JVM clock " + Instant.now() + ": handshake OK, server certificate "
                    + c.getSubjectX500Principal() + ", notAfter " + c.getNotAfter().toInstant());
                return;
            } catch (Exception e) {
                last = e;
                for (Throwable t = e; t != null; t = t.getCause()) {
                    if (t instanceof CertificateException) {
                        System.out.println("JVM clock " + Instant.now() + ": handshake REJECTED");
                        for (Throwable u = e; u != null; u = u.getCause()) {
                            System.out.println("  " + u.getClass().getName() + ": " + u.getMessage());
                        }
                        System.exit(1);
                    }
                }
                Thread.sleep(500); // etcd is not listening yet
            }
        }
        System.out.println("no handshake after 60 attempts, last error: " + last);
        System.exit(2);
    }
}
