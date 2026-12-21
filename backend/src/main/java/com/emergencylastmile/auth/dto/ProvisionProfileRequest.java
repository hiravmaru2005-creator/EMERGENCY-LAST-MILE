package com.emergencylastmile.auth.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

/**
 * Optional profile details for first-time provisioning.
 *
 * <p>Only {@code fullName} and {@code phoneNumber} are accepted. Identity always comes from the verified JWT and the
 * role is always {@code COMMUNITY_MEMBER}. Any other field (for example {@code role}, {@code userId}, {@code user_id})
 * is captured and the request is rejected with {@code 400 UNSUPPORTED_FIELDS}, never silently applied.
 */
public class ProvisionProfileRequest {

    private static final int MAX_CAPTURED_FIELD_NAME_LENGTH = 64;
    private static final int MAX_CAPTURED_FIELDS = 20;

    @Size(max = 150)
    @Pattern(regexp = "^[^\\p{Cntrl}]*$", message = "must not contain control characters")
    private String fullName;

    @Pattern(regexp = "^\\+?[0-9][0-9 ()-]{5,28}$", message = "must be a phone number of 6-30 characters")
    private String phoneNumber;

    @JsonIgnore
    private final Set<String> unsupportedFields = new TreeSet<>();

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    @JsonAnySetter
    public void captureUnsupportedField(String name, Object ignoredValue) {
        if (unsupportedFields.size() < MAX_CAPTURED_FIELDS) {
            unsupportedFields.add(name.length() > MAX_CAPTURED_FIELD_NAME_LENGTH
                    ? name.substring(0, MAX_CAPTURED_FIELD_NAME_LENGTH)
                    : name);
        }
    }

    @JsonIgnore
    public Set<String> getUnsupportedFields() {
        return Collections.unmodifiableSet(unsupportedFields);
    }
}
