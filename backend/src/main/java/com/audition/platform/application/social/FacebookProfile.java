package com.audition.platform.application.social;

/** Graph {@code /me?fields=id,name,email} 결과. 이메일은 없을 수 있다. */
public record FacebookProfile(String id, String name, String email) {
}
