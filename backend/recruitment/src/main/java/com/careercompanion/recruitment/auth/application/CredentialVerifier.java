package com.careercompanion.recruitment.auth.application;

import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Component
@Profile("identity")
public class CredentialVerifier {

    private final PasswordEncoder passwordEncoder;

    public CredentialVerifier(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    public boolean matchesBcrypt(String rawPassword, String storedHash) {
        return storedHash != null && passwordEncoder.matches(rawPassword, storedHash);
    }

    public boolean matchesLegacyMd5(String rawPassword, String storedHash) {
        if (storedHash == null) {
            return false;
        }
        byte[] actual = md5Hex(rawPassword).getBytes(StandardCharsets.US_ASCII);
        byte[] expected = storedHash.toLowerCase().getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(actual, expected);
    }

    public String bcrypt(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }

    private String md5Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("MD5 is unavailable for legacy credential migration", exception);
        }
    }
}
