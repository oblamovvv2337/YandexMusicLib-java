package ru.oblamovvv.yandexmusiclib;

import lombok.Getter;
import org.json.JSONObject;
import ru.oblamovvv.yandexmusiclib.exeptions.NoTokenFoundException;
import org.springframework.scheduling.annotation.Async;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

public class Token {
    private static @Getter String token = "";
    private static @Getter Integer userId;
    private static final String GetTokenUrl = "https://oauth.yandex.com/token";

    @Deprecated
    public static String getTokenWithPassword(String login, String password) {
        JSONObject obj;
        try {
            obj = NetworkManager.postReq(GetTokenUrl, "grant_type=password&client_id=23cabbbdc6cd418abb4b39c32c41195d&client_secret=53bc75238f0c4d08a118e51fe9203300&username="+login+"&password="+password).get();
        } catch (IOException | ExecutionException | InterruptedException e) {
            throw new RuntimeException(e);
        }

        String token = obj.getString("access_token");
        Token.token = token;
        Token.userId = obj.getInt("uid");

        return token;
    }

    public static void setToken(String token) {
        Token.token = Objects.requireNonNullElse(token, "").trim();
    }

    public static void clear() {
        Token.token = "";
        Token.userId = null;
    }

    public static void setUserId(Integer userId) {
        Token.userId = userId;
    }

    @Async
    public static CompletableFuture<Integer> initUserId() throws IOException, ExecutionException, InterruptedException, NoTokenFoundException {
        if (Objects.equals(token, "")) {
            throw new NoTokenFoundException();
        }

        JSONObject status = NetworkManager.getWithHeaders("https://api.music.yandex.net/account/status", true).get();
        JSONObject account = status.getJSONObject("result").getJSONObject("account");
        userId = account.getInt("uid");
        return CompletableFuture.completedFuture(userId);
    }
}
