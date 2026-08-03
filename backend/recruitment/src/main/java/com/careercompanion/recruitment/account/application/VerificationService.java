package com.careercompanion.recruitment.account.application;

import com.careercompanion.recruitment.account.application.AccountAuxiliaryViews.VerificationDelivery;
import com.careercompanion.recruitment.account.application.ContactNormalizer.ContactType;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Profile("identity")
public class VerificationService {

    private static final int CODE_TTL_SECONDS = 300;
    private static final int RATE_SECONDS = 60;
    private static final int MAX_ATTEMPTS = 5;
    private static final int TICKET_TTL_SECONDS = 300;
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final DefaultRedisScript<String> VERIFY_SCRIPT =
            new DefaultRedisScript<>("""
                    local function secure_equals(left, right)
                      if not left or not right then
                        return false
                      end
                      local left_length = string.len(left)
                      local right_length = string.len(right)
                      local difference = left_length == right_length and 0 or 1
                      local maximum = math.max(left_length, right_length)
                      for index = 1, maximum do
                        local left_byte = string.byte(left, index) or 0
                        local right_byte = string.byte(right, index) or 0
                        difference = bit.bor(
                          difference,
                          bit.bxor(left_byte, right_byte)
                        )
                      end
                      return difference == 0
                    end
                    if redis.call('EXISTS', KEYS[2]) == 1 then
                      return 'RATE_LIMITED'
                    end
                    local values = redis.call(
                      'HMGET',
                      KEYS[1],
                      'hmac',
                      'remaining',
                      'principalId',
                      'accountVersion',
                      'contactDigest',
                      'nonce',
                      'verifiable'
                    )
                    local actual = values[1]
                    local remaining_before = values[2]
                    local principal_id = values[3]
                    local account_version = values[4]
                    local contact_digest = values[5]
                    local nonce = values[6]
                    local verifiable = values[7]
                    if not actual or not remaining_before
                       or principal_id == false or account_version == false
                       or not contact_digest or not nonce or not verifiable then
                      return 'EXPIRED'
                    end
                    local hmac_matches = secure_equals(actual, ARGV[1])
                    local digest_matches = secure_equals(contact_digest, ARGV[2])
                    if verifiable == '1'
                       and hmac_matches and digest_matches then
                      redis.call('DEL', KEYS[1])
                      redis.call('DEL', KEYS[2])
                      return 'OK|' .. principal_id
                        .. '|' .. account_version
                        .. '|' .. contact_digest
                    end
                    local remaining = redis.call('HINCRBY', KEYS[1], 'remaining', -1)
                    if remaining <= 0 then
                      local ttl = redis.call('PTTL', KEYS[1])
                      redis.call('DEL', KEYS[1])
                      if ttl > 0 then
                        redis.call('SET', KEYS[2], '1', 'PX', ttl)
                      end
                    end
                    return 'INVALID'
                    """, String.class);

    private static final DefaultRedisScript<String> CONSUME_SCRIPT =
            new DefaultRedisScript<>("""
                    local value = redis.call('GET', KEYS[1])
                    if not value then
                      return nil
                    end
                    redis.call('DEL', KEYS[1])
                    return value
                    """, String.class);

    private final StringRedisTemplate redis;
    private final VerificationProperties properties;
    private final Environment environment;

    public VerificationService(
            StringRedisTemplate redis,
            VerificationProperties properties,
            Environment environment
    ) {
        this.redis = redis;
        this.properties = properties;
        this.environment = environment;
    }

    @PostConstruct
    void validateEchoProfile() {
        if (!properties.isLocalCodeEcho()) {
            return;
        }
        Set<String> active = Set.of(environment.getActiveProfiles());
        boolean allowed = active.equals(Set.of("identity", "local"))
                || active.equals(Set.of("identity", "local-e2e"));
        if (!allowed || active.contains("prod") || active.contains("staging")) {
            throw new IllegalStateException(
                    "Local verification code echo is not allowed for active profiles"
            );
        }
        requireSecret();
    }

    public VerificationDelivery send(
            VerificationPurpose purpose,
            ContactType contactType,
            String normalizedContact,
            String maskedContact,
            Long principalId,
            Integer accountVersion
    ) {
        return send(
                purpose,
                contactType,
                normalizedContact,
                maskedContact,
                principalId,
                accountVersion,
                true
        );
    }

    public VerificationDelivery sendUnverifiable(
            VerificationPurpose purpose,
            ContactType contactType,
            String normalizedContact,
            String maskedContact
    ) {
        return send(
                purpose,
                contactType,
                normalizedContact,
                maskedContact,
                null,
                null,
                false
        );
    }

    private VerificationDelivery send(
            VerificationPurpose purpose,
            ContactType contactType,
            String normalizedContact,
            String maskedContact,
            Long principalId,
            Integer accountVersion,
            boolean verifiable
    ) {
        if (!properties.isLocalCodeEcho()) {
            throw AccountAuxiliaryException.deliveryUnavailable();
        }
        byte[] secret = requireSecret();
        String contactDigest = sha256(normalizedContact);
        String base = baseKey(purpose, contactDigest);
        String rateKey = base + ":rate";
        String codeKey = base + ":code";
        String exhaustedKey = base + ":exhausted";
        try {
            Boolean accepted = redis.opsForValue().setIfAbsent(
                    rateKey,
                    "1",
                    Duration.ofSeconds(RATE_SECONDS)
            );
            if (!Boolean.TRUE.equals(accepted)) {
                throw AccountAuxiliaryException.verificationRateLimited();
            }
            redis.delete(exhaustedKey);
            String code = String.format("%06d", RANDOM.nextInt(1_000_000));
            String nonce = randomToken(16);
            String codeHmac = hmac(
                    secret,
                    codeHmacPayload(purpose, contactDigest, code)
            );
            redis.opsForHash().putAll(codeKey, Map.of(
                    "nonce", nonce,
                    "hmac", verifiable ? codeHmac : randomToken(32),
                    "remaining", Integer.toString(MAX_ATTEMPTS),
                    "principalId", principalId == null ? "" : principalId.toString(),
                    "accountVersion", accountVersion == null ? "" : accountVersion.toString(),
                    "contactDigest", contactDigest,
                    "verifiable", verifiable ? "1" : "0"
            ));
            redis.expire(codeKey, Duration.ofSeconds(CODE_TTL_SECONDS));
            return new VerificationDelivery(
                    contactType,
                    maskedContact,
                    CODE_TTL_SECONDS,
                    RATE_SECONDS,
                    code
            );
        }
        catch (AccountAuxiliaryException exception) {
            throw exception;
        }
        catch (DataAccessException exception) {
            throw AccountAuxiliaryException.verificationUnavailable();
        }
    }

    public VerificationBinding verify(
            VerificationPurpose purpose,
            String normalizedContact,
            String code
    ) {
        if (code == null || !code.matches("^\\d{6}$")) {
            throw AccountAuxiliaryException.verificationInvalid();
        }
        byte[] secret = requireSecret();
        String contactDigest = sha256(normalizedContact);
        String base = baseKey(purpose, contactDigest);
        String codeKey = base + ":code";
        String exhaustedKey = base + ":exhausted";
        try {
            String expected = hmac(
                    secret,
                    codeHmacPayload(purpose, contactDigest, code)
            );
            String result = redis.execute(
                    VERIFY_SCRIPT,
                    List.of(codeKey, exhaustedKey),
                    expected,
                    contactDigest
            );
            if (result == null) {
                throw AccountAuxiliaryException.verificationUnavailable();
            }
            if ("RATE_LIMITED".equals(result)) {
                throw AccountAuxiliaryException.verificationRateLimited();
            }
            if ("EXPIRED".equals(result)) {
                throw AccountAuxiliaryException.verificationExpired();
            }
            if ("INVALID".equals(result)) {
                throw AccountAuxiliaryException.verificationInvalid();
            }
            String[] parts = result.split("\\|", -1);
            if (parts.length != 4 || !"OK".equals(parts[0])) {
                throw AccountAuxiliaryException.verificationUnavailable();
            }
            return new VerificationBinding(
                    parseLong(parts[1]),
                    parseInteger(parts[2]),
                    parts[3]
            );
        }
        catch (AccountAuxiliaryException exception) {
            throw exception;
        }
        catch (DataAccessException exception) {
            throw AccountAuxiliaryException.verificationUnavailable();
        }
    }

    public String issueResetTicket(VerificationBinding binding) {
        if (binding.principalId() == null || binding.accountVersion() == null) {
            throw AccountAuxiliaryException.verificationInvalid();
        }
        byte[] secret = requireSecret();
        String ticket = randomToken(32);
        String key = ticketKey(hmac(secret, ticket));
        String value = binding.principalId()
                + "|" + binding.accountVersion()
                + "|" + binding.contactDigest();
        try {
            redis.opsForValue().set(key, value, Duration.ofSeconds(TICKET_TTL_SECONDS));
            return ticket;
        }
        catch (DataAccessException exception) {
            throw AccountAuxiliaryException.verificationUnavailable();
        }
    }

    public ResetBinding consumeResetTicket(String ticket) {
        if (ticket == null || ticket.length() < 40 || ticket.length() > 128) {
            throw AccountAuxiliaryException.resetTicketInvalid();
        }
        byte[] secret = requireSecret();
        try {
            String value = redis.execute(
                    CONSUME_SCRIPT,
                    List.of(ticketKey(hmac(secret, ticket)))
            );
            if (value == null) {
                throw AccountAuxiliaryException.resetTicketInvalid();
            }
            String[] parts = value.split("\\|", -1);
            if (parts.length != 3) {
                throw AccountAuxiliaryException.resetTicketInvalid();
            }
            return new ResetBinding(
                    Long.parseLong(parts[0]),
                    Integer.parseInt(parts[1]),
                    parts[2]
            );
        }
        catch (AccountAuxiliaryException exception) {
            throw exception;
        }
        catch (DataAccessException | NumberFormatException exception) {
            throw AccountAuxiliaryException.verificationUnavailable();
        }
    }

    public int ticketTtlSeconds() {
        return TICKET_TTL_SECONDS;
    }

    private byte[] requireSecret() {
        byte[] value = properties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (value.length < 32) {
            throw AccountAuxiliaryException.verificationUnavailable();
        }
        return value;
    }

    private String baseKey(VerificationPurpose purpose, String contactDigest) {
        String prefix = properties.getKeyPrefix();
        if (prefix == null
                || !prefix.matches("^cc:[a-z0-9:-]{1,80}$")) {
            throw AccountAuxiliaryException.verificationUnavailable();
        }
        return prefix + ":" + purpose.name().toLowerCase() + ":" + contactDigest;
    }

    private String ticketKey(String ticketDigest) {
        return properties.getKeyPrefix() + ":reset-ticket:" + ticketDigest;
    }

    private String codeHmacPayload(
            VerificationPurpose purpose,
            String contactDigest,
            String code
    ) {
        return purpose.name()
                + "|" + contactDigest
                + "|" + code;
    }

    private String hmac(byte[] secret, String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                    mac.doFinal(value.getBytes(StandardCharsets.UTF_8))
            );
        }
        catch (GeneralSecurityException exception) {
            throw AccountAuxiliaryException.verificationUnavailable();
        }
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                    digest.digest(value.getBytes(StandardCharsets.UTF_8))
            );
        }
        catch (GeneralSecurityException exception) {
            throw AccountAuxiliaryException.verificationUnavailable();
        }
    }

    private String randomToken(int bytes) {
        byte[] value = new byte[bytes];
        RANDOM.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private Long parseLong(Object value) {
        return value == null || value.toString().isBlank()
                ? null
                : Long.parseLong(value.toString());
    }

    private Integer parseInteger(Object value) {
        return value == null || value.toString().isBlank()
                ? null
                : Integer.parseInt(value.toString());
    }

    public record VerificationBinding(
            Long principalId,
            Integer accountVersion,
            String contactDigest
    ) {
    }

    public record ResetBinding(
            long principalId,
            int accountVersion,
            String contactDigest
    ) {
    }
}
