package com.yournextcut.push;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 웹 푸시 내용 암호화 (RFC 8291, 본문 형식은 RFC 8188 aes128gcm). 라이브러리 없이 JDK 암호화 기능만 씀 (web-push.md 5장).
 *
 * <p>브라우저가 준 공개 키(ua_public)와 인증 비밀(auth)로, 그 브라우저만 풀 수 있게 암호화함.
 * 보낼 때마다 서버 임시 키 쌍(as)을 새로 만들고 ECDH로 공유 비밀을 구한 뒤 HKDF로 내용 키(CEK)와 NONCE를 뽑음.
 * 푸시 서비스(구글·애플)는 중간에서 내용을 읽을 수 없음
 */
public final class WebPushCrypto {

    /** 레코드 크기. 알림 내용은 작아서 레코드 하나에 다 들어감 */
    static final int RECORD_SIZE = 4096;
    private static final int TAG_LENGTH = 16;
    private static final ECParameterSpec P256 = p256();
    private static final SecureRandom RANDOM = new SecureRandom();

    private WebPushCrypto() {
    }

    /** 보낼 본문 = 헤더(salt 16 + 레코드 크기 4 + 키 길이 1 + 서버 임시 공개 키 65) + 암호문 */
    public static byte[] encrypt(byte[] plaintext, byte[] uaPublic, byte[] authSecret) {
        KeyPair ephemeral = generateKeyPair();
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return encrypt(plaintext, uaPublic, authSecret, ephemeral, salt);
    }

    /** 테스트용: 임시 키와 salt를 정해서 (RFC 8291 부록 A 값과 비교) */
    static byte[] encrypt(byte[] plaintext, byte[] uaPublic, byte[] authSecret, KeyPair asKeys, byte[] salt) {
        if (plaintext.length + 1 + TAG_LENGTH > RECORD_SIZE) {
            throw new IllegalArgumentException("알림 내용이 너무 큼: " + plaintext.length + "바이트");
        }
        try {
            byte[] asPublic = encodePoint((ECPublicKey) asKeys.getPublic());
            // 1) ECDH: 서버 임시 개인 키 × 브라우저 공개 키
            KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
            agreement.init(asKeys.getPrivate());
            agreement.doPhase(decodePublicKey(uaPublic), true);
            byte[] ecdhSecret = agreement.generateSecret();

            // 2) 브라우저 인증 비밀(auth)을 섞어 IKM (3.3절)
            byte[] prkKey = hmac(authSecret, ecdhSecret);
            byte[] keyInfo = concat(ascii("WebPush: info\0"), uaPublic, asPublic);
            byte[] ikm = hmac(prkKey, concat(keyInfo, new byte[] {1}));

            // 3) salt로 CEK(16바이트)와 NONCE(12바이트) (RFC 8188 2.2·2.3절)
            byte[] prk = hmac(salt, ikm);
            byte[] cek = Arrays.copyOf(hmac(prk, concat(ascii("Content-Encoding: aes128gcm\0"), new byte[] {1})), 16);
            byte[] nonce = Arrays.copyOf(hmac(prk, concat(ascii("Content-Encoding: nonce\0"), new byte[] {1})), 12);

            // 4) 마지막 레코드 표시 0x02를 붙여 AES-128-GCM
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(TAG_LENGTH * 8, nonce));
            byte[] ciphertext = cipher.doFinal(concat(plaintext, new byte[] {2}));

            ByteBuffer header = ByteBuffer.allocate(16 + 4 + 1 + asPublic.length);
            header.put(salt).putInt(RECORD_SIZE).put((byte) asPublic.length).put(asPublic);
            return concat(header.array(), ciphertext);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("웹 푸시 암호화 실패", e);
        }
    }

    // --- P-256 키 다루기 (VapidSigner도 씀) ---

    static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"), RANDOM);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 압축하지 않은 점 65바이트 (0x04 || X 32 || Y 32) → 공개 키. 곡선 위의 점이 아니면 예외 */
    static ECPublicKey decodePublicKey(byte[] point) throws GeneralSecurityException {
        if (point.length != 65 || point[0] != 4) {
            throw new GeneralSecurityException("P-256 공개 키 형식이 아님");
        }
        ECPoint w = new ECPoint(new BigInteger(1, Arrays.copyOfRange(point, 1, 33)),
                new BigInteger(1, Arrays.copyOfRange(point, 33, 65)));
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(w, P256));
    }

    /** 개인 키 32바이트 → 개인 키 */
    static ECPrivateKey decodePrivateKey(byte[] d) throws GeneralSecurityException {
        if (d.length != 32) {
            throw new GeneralSecurityException("P-256 개인 키는 32바이트");
        }
        return (ECPrivateKey) KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(new BigInteger(1, d), P256));
    }

    /** 공개 키 → 65바이트 */
    static byte[] encodePoint(ECPublicKey key) {
        return concat(new byte[] {4}, unsigned32(key.getW().getAffineX()), unsigned32(key.getW().getAffineY()));
    }

    static byte[] base64Url(String value) {
        return Base64.getUrlDecoder().decode(value);
    }

    static String base64Url(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private static byte[] unsigned32(BigInteger value) {
        byte[] bytes = value.toByteArray(); // 부호 바이트가 붙거나 앞의 0이 빠질 수 있어 32바이트로 맞춤
        byte[] out = new byte[32];
        int length = Math.min(bytes.length, 32);
        System.arraycopy(bytes, bytes.length - length, out, 32 - length, length);
        return out;
    }

    private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    private static byte[] ascii(String value) {
        return value.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] concat(byte[]... parts) {
        int length = 0;
        for (byte[] part : parts) {
            length += part.length;
        }
        ByteBuffer buffer = ByteBuffer.allocate(length);
        for (byte[] part : parts) {
            buffer.put(part);
        }
        return buffer.array();
    }

    private static ECParameterSpec p256() {
        try {
            AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
            parameters.init(new ECGenParameterSpec("secp256r1"));
            return parameters.getParameterSpec(ECParameterSpec.class);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
