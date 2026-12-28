package com.audition.platform.application.social;

/** Facebook Graph 호출. 테스트에서는 네트워크 없이 대체한다. */
public interface FacebookGraphApi {
    FacebookDebugToken debugToken(String inputToken);

    FacebookProfile fetchMe(String userAccessToken);
}
