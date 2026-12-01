package com.audition.platform.application.iap;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.util.Base64;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.security.cert.CertPath;
import java.security.cert.CertPathValidator;
import java.security.cert.CertificateFactory;
import java.security.cert.PKIXParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Validates Apple App Store JWS ({@code x5c} chain anchored on Apple Root CA - G3, OID policy, expiry) and ES256 signature.
 * Fail-closed: any failure returns {@code false}.
 */
@Component
public class IapAppleJwsChainValidator {

    private final Set<TrustAnchor> trustAnchors;

    public IapAppleJwsChainValidator() {
        this(loadAppleRootG3());
    }

    IapAppleJwsChainValidator(Set<TrustAnchor> trustAnchors) {
        this.trustAnchors = trustAnchors;
    }

    public boolean verifyProductionJws(String jws) {
        if (jws == null || jws.isBlank()) {
            return false;
        }
        try {
            SignedJWT signed = SignedJWT.parse(jws);
            if (!JWSAlgorithm.ES256.equals(signed.getHeader().getAlgorithm())) {
                return false;
            }
            List<Base64> x5c = signed.getHeader().getX509CertChain();
            if (x5c == null || x5c.size() < 2) {
                return false;
            }
            List<X509Certificate> chain = parseChain(x5c);
            if (!validateCertificatePolicies(chain)) {
                return false;
            }
            if (!validatePkix(chain)) {
                return false;
            }
            if (!validateNotExpired(chain)) {
                return false;
            }
            X509Certificate leaf = chain.get(0);
            ECKey jwk = ECKey.parse(leaf);
            ECDSAVerifier verifier = new ECDSAVerifier(jwk);
            return signed.verify(verifier);
        } catch (Exception ex) {
            return false;
        }
    }

    private static boolean validateCertificatePolicies(List<X509Certificate> chain) {
        X509Certificate leaf = chain.get(0);
        if (!hasExtensionOid(leaf, IapAppleCertificateOids.LEAF_STORE_SIGNING)) {
            return false;
        }
        boolean wwdrFound = false;
        for (int i = 1; i < chain.size(); i++) {
            if (hasExtensionOid(chain.get(i), IapAppleCertificateOids.INTERMEDIATE_WWDR)) {
                wwdrFound = true;
                break;
            }
        }
        return wwdrFound;
    }

    static boolean hasExtensionOid(X509Certificate cert, String oid) {
        if (cert.getExtensionValue(oid) != null) {
            return true;
        }
        if (cert.getCriticalExtensionOIDs() != null) {
            for (String listed : cert.getCriticalExtensionOIDs()) {
                if (oid.equals(listed)) {
                    return true;
                }
            }
        }
        if (cert.getNonCriticalExtensionOIDs() != null) {
            for (String listed : cert.getNonCriticalExtensionOIDs()) {
                if (oid.equals(listed)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean validatePkix(List<X509Certificate> chain) throws Exception {
        CertificateFactory factory = CertificateFactory.getInstance("X.509");
        CertPath path = factory.generateCertPath(chain.subList(0, chain.size()));
        PKIXParameters params = new PKIXParameters(trustAnchors);
        params.setRevocationEnabled(false);
        params.setDate(Date.from(Instant.now()));
        CertPathValidator.getInstance("PKIX").validate(path, params);
        return true;
    }

    private static boolean validateNotExpired(List<X509Certificate> chain) {
        Instant now = Instant.now();
        for (X509Certificate cert : chain) {
            try {
                cert.checkValidity(Date.from(now));
            } catch (Exception ex) {
                return false;
            }
        }
        return true;
    }

    private static List<X509Certificate> parseChain(List<Base64> x5c) throws Exception {
        CertificateFactory factory = CertificateFactory.getInstance("X.509");
        List<X509Certificate> out = new ArrayList<>();
        for (Base64 entry : x5c) {
            try (InputStream in = new ByteArrayInputStream(entry.decode())) {
                out.add((X509Certificate) factory.generateCertificate(in));
            }
        }
        return out;
    }

    private static Set<TrustAnchor> loadAppleRootG3() {
        try (InputStream in = new ClassPathResource("certs/apple-root-ca-g3.pem").getInputStream()) {
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            X509Certificate root = (X509Certificate) factory.generateCertificate(in);
            Set<TrustAnchor> anchors = new HashSet<>();
            anchors.add(new TrustAnchor(root, null));
            return anchors;
        } catch (Exception ex) {
            throw new IllegalStateException("Apple Root CA - G3 trust anchor missing", ex);
        }
    }
}