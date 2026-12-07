package pe.limpieza.api.push;

import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;

/** Llaves P-256 en el formato de la Web Push API (base64url sin relleno). */
public final class TestKeys {

    private TestKeys() {
    }

    public record Pair(String publicKey, String privateKey) {
    }

    public static Pair generate() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
            g.initialize(new ECGenParameterSpec("secp256r1"));
            KeyPair kp = g.generateKeyPair();
            ECPublicKey pub = (ECPublicKey) kp.getPublic();
            byte[] point = new byte[65];
            point[0] = 0x04;
            copy32(pub.getW().getAffineX(), point, 1);
            copy32(pub.getW().getAffineY(), point, 33);
            byte[] d = new byte[32];
            copy32(((ECPrivateKey) kp.getPrivate()).getS(), d, 0);
            return new Pair(b64(point), b64(d));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static String randomAuth() {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        return b64(b);
    }

    private static void copy32(BigInteger n, byte[] out, int offset) {
        byte[] raw = n.toByteArray();
        int len = Math.min(raw.length, 32);
        System.arraycopy(raw, raw.length - len, out, offset + 32 - len, len);
    }

    private static String b64(byte[] b) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
}
