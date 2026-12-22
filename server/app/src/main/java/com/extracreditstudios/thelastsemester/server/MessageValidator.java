package com.extracreditstudios.thelastsemester.server;

import com.extracreditstudios.thelastsemester.shared.messages.ChangePassword;
import com.extracreditstudios.thelastsemester.shared.messages.Delete;
import com.extracreditstudios.thelastsemester.shared.messages.Login;
import com.extracreditstudios.thelastsemester.shared.messages.Register;
import com.extracreditstudios.thelastsemester.shared.messages.SelectAction;
import com.extracreditstudios.thelastsemester.shared.messages.SelectCharacter;
import com.extracreditstudios.thelastsemester.shared.messages.SelectShopAbility;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.*;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;

import java.util.ArrayList;
import java.util.List;

public class MessageValidator {

    public static boolean validateUsername(String username) {
        return username != null && username.matches("[A-Za-z0-9_]{3,20}");
    }

    public static boolean validatePassword(String password) {
        return password != null && password.length() >= 15
            && password.length() <= 128;
    }

    public static boolean validateSessionToken(String sessionToken) {
        return sessionToken != null && sessionToken.matches("[A-Za-z0-9+/]{42}[AEIMQUYcgkosw048]=");
    }

    public static ChangePassword.Request validateChangePasswordRequest(Context ctx) {
        ChangePassword.Request request;
        try {
            request = REQUEST_BODY_READER.forType(ChangePassword.Request.class).readValue(ctx.body());
        } catch (JsonProcessingException ignored) {
            throw new BadRequestResponse("Invalid password change request");
        }
        if (request == null) {
            throw new BadRequestResponse("A JSON body with two passwords is required");
        }
        if (!validatePassword(request.old_password())) {
            throw passwordError("Old password", request.old_password());
        }
        if (!validatePassword(request.new_password())) {
            throw passwordError("New password", request.new_password());
        }
        return request;
    }

    private static BadRequestResponse passwordError(String field, String password) {
        return new BadRequestResponse(field + (password == null || password.isEmpty()
                ? " is required" : " must be 15-128 characters long"));
    }

    private static final ObjectReader REQUEST_BODY_READER = new ObjectMapper()
        .readerFor(JsonNode.class)
        .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private static JsonNode readDeleteBody(Context ctx) {
        try {
            JsonNode body = REQUEST_BODY_READER.readValue(ctx.body());
            JsonNode password = body.path("password");
            if (body.isObject() && password.isTextual() && validatePassword(password.textValue())) {
                return body;
            }
        } catch (JsonProcessingException ignored) {
        }
        throw new BadRequestResponse("Expected a JSON body with a password");
    }

    public static Delete.Request validateDeleteRequest(Context ctx) {
        JsonNode body = readDeleteBody(ctx);
        if (body.size() != 1) {
            throw new BadRequestResponse("Expected a JSON body with only a password");
        }
        return new Delete.Request(body.get("password").textValue());
    }

    public static Delete.WithCredentialsRequest validateDeleteWithCredentialsRequest(Context ctx) {
        JsonNode body = readDeleteBody(ctx);
        String username = body.path("username").textValue();
        if (body.size() != 2 || !validateUsername(username)) {
            throw new BadRequestResponse("Expected a JSON body with a valid username and a password");
        }
        return new Delete.WithCredentialsRequest(username, body.get("password").textValue());
    }

    public static SelectCharacter.Request validateSelectCharacterRequest(Context ctx) {
        try {
            JsonNode body = REQUEST_BODY_READER.readValue(ctx.body());
            JsonNode characterId = body.path("character_id");
            // isInt() rejects strings, decimals and numbers outside the int range
            if (body.isObject() && body.size() == 1 && characterId.isInt()
                && SelectCharacter.isSelectableCharacterId(characterId.intValue())) {
                return new SelectCharacter.Request(characterId.intValue());
            }
        } catch (JsonProcessingException ignored) {
        }
        throw new BadRequestResponse("Expected a JSON body with a valid character_id");
    }

    private record Credentials(String username, String password) {}

    private static Credentials readAndValidateRegisterLoginBody(Context ctx) {
        try{
            JsonNode body = REQUEST_BODY_READER.readValue(ctx.body());
            if (!body.isObject() || body.size() != 2) {
                throw new BadRequestResponse("Expected a JSON body with only a username and a password");
            }
            String username = body.path("username").textValue();
            String password = body.path("password").textValue();
            List<String> errors = new ArrayList<>();
            if (!validateUsername(username)) {
                errors.add("Username must be 3-20 characters: letters, digits, _");
            }
            if (!validatePassword(password)) {
                errors.add("Password must be 15-128 characters");
            }
            if (!errors.isEmpty()) {
                throw new BadRequestResponse(String.join("; ", errors));
            }
            return new Credentials(username, password);
        } catch (JsonProcessingException ignored) {
        }
        throw new BadRequestResponse("Expected a JSON body with a username and a password");
    }

    public static Login.Request validateLoginRequest(Context ctx) {
        Credentials credentials = readAndValidateRegisterLoginBody(ctx);
        return new Login.Request(credentials.username(), credentials.password());
    }

    public static Register.Request validateRegisterRequest(Context ctx) {
        Credentials credentials = readAndValidateRegisterLoginBody(ctx);
        return new Register.Request(credentials.username(), credentials.password());
    }

    public static SelectAction.Request validateSelectAction(Context ctx) {
        return ctx.bodyValidator(SelectAction.Request.class)
            .check(r -> r.lobbyId() != null && !r.lobbyId().isBlank(), "Lobby ID is required")
            .check(r -> r.matchId() != null && !r.matchId().isBlank(), "Match ID is required")
            .check(r -> r.turn() != null && r.turn() >= 1, "Turn must be at least 1")
            .check(r -> r.ability() != null
                    && r.ability().name() != null && !r.ability().name().isBlank()
                    && r.ability().baseDamage() >= 0 && r.ability().energyCost() >= 0
                    && r.ability().speed() >= 0
                    && r.ability().description() != null && !r.ability().description().isBlank(),
                "Ability must have a name and description, with non-negative damage, energy cost and speed")
            .get();
    }

    public static SelectShopAbility.Request validateSelectShopAbility(Context ctx) {
        return ctx.bodyValidator(SelectShopAbility.Request.class)
            .check(r -> r.lobbyId() != null && !r.lobbyId().isBlank(), "Lobby ID is required")
            .check(r -> r.stateVersion() >= 0, "State version must be non-negative")
            .check(r -> r.offerIndex() >= 0, "Invalid offer index")
            .get();
    }

}
