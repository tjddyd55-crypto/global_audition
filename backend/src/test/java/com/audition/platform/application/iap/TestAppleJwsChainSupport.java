package com.audition.platform.application.iap;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.util.Base64;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Security;
import java.security.interfaces.ECPrivateKey;
import java.security.cert.TrustAnchor;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Set;

/** Builds a minimal EC chain with Apple policy OIDs for JWS chain validation ITs. */
final class TestAppleJwsChainSupport {

    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    record AppleTestChain(
            KeyPair rootKey,
            X509Certificate rootCert,
            KeyPair intermediateKey,
            X509Certificate intermediateCert,
            KeyPair leafKey,
            X509Certificate leafCert) {}

    static AppleTestChain buildChain(Instant leafNotBefore, Instant leafNotAfter) throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("EC");
        gen.initialize(256);
        KeyPair rootKey = gen.generateKeyPair();
        KeyPair intermediateKey = gen.generateKeyPair();
        KeyPair leafKey = gen.generateKeyPair();

        Instant now = Instant.now();
        X500Name rootDn = new X500Name("CN=Test Apple Root");
        X500Name interDn = new X500Name("CN=Test Apple WWDR");
        X500Name leafDn = new X500Name("CN=Test Apple Store Leaf");
        X509Certificate rootCert = signCert(
                rootDn,
                rootKey,
                rootKey,
                rootDn,
                BigInteger.ONE,
                now.minus(1, ChronoUnit.DAYS),
                now.plus(3650, ChronoUnit.DAYS),
                null,
                true);
        X509Certificate intermediateCert = signCert(
                rootDn,
                rootKey,
                intermediateKey,
                interDn,
                BigInteger.TWO,
                now.minus(1, ChronoUnit.DAYS),
                now.plus(1825, ChronoUnit.DAYS),
                IapAppleCertificateOids.INTERMEDIATE_WWDR,
                true);
        X509Certificate leafCert = signCert(
                interDn,
                intermediateKey,
                leafKey,
                leafDn,
                BigInteger.valueOf(3),
                leafNotBefore,
                leafNotAfter,
                IapAppleCertificateOids.LEAF_STORE_SIGNING,
                false);

        return new AppleTestChain(rootKey, rootCert, intermediateKey, intermediateCert, leafKey, leafCert);
    }

    static Set<TrustAnchor> trustAnchors(AppleTestChain chain) {
        return Set.of(new TrustAnchor(chain.rootCert(), null));
    }

    static String mintEs256Jws(AppleTestChain chain, String payloadJson) throws Exception {
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.ES256)
                .x509CertChain(List.of(
                        Base64.encode(chain.leafCert().getEncoded()),
                        Base64.encode(chain.intermediateCert().getEncoded())))
                .build();
        JWSObject jwsObject = new JWSObject(header, new Payload(payloadJson));
        jwsObject.sign(new ECDSASigner((ECPrivateKey) chain.leafKey().getPrivate()));
        return jwsObject.serialize();
    }

    static String mintTamperedJws(AppleTestChain chain, String payloadJson) throws Exception {
        String valid = mintEs256Jws(chain, payloadJson);
        return valid.substring(0, valid.length() - 4) + "AAAA";
    }

    private static X509Certificate signCert(
            X500Name issuer,
            KeyPair issuerKeys,
            KeyPair subjectKeys,
            X500Name subject,
            BigInteger serial,
            Instant notBefore,
            Instant notAfter,
            String applePolicyOid,
            boolean certificateAuthority)
            throws Exception {
        JcaX509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                issuer,
                serial,
                Date.from(notBefore),
                Date.from(notAfter),
                subject,
                subjectKeys.getPublic());
        builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(certificateAuthority));
        int keyUsage = certificateAuthority
                ? KeyUsage.keyCertSign | KeyUsage.cRLSign
                : KeyUsage.digitalSignature;
        builder.addExtension(Extension.keyUsage, true, new KeyUsage(keyUsage));
        if (applePolicyOid != null) {
            builder.addExtension(
                    new ASN1ObjectIdentifier(applePolicyOid),
                    false,
                    new byte[] {0x05, 0x00});
        }
        var signer = new JcaContentSignerBuilder("SHA256withECDSA")
                .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                .build(issuerKeys.getPrivate());
        var holder = builder.build(signer);
        return new JcaX509CertificateConverter()
                .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                .getCertificate(holder);
    }
}