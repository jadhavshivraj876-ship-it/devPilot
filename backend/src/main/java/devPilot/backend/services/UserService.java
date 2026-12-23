package devPilot.backend.services;

import java.util.Map;
import java.util.UUID;

import org.springframework.security.crypto.encrypt.TextEncryptor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import devPilot.backend.entity.User;
import devPilot.backend.repository.UserRepository;

@Service
public class UserService {
    public final UserRepository userRepository;
    public final TextEncryptor tokenEncryptor ;

    public UserService(UserRepository userRepository, TextEncryptor tokenEncryptor) {
        this.userRepository = userRepository;
        this.tokenEncryptor = tokenEncryptor;
    }

    @Transactional
public User upsertFromGitHub(Map<String, Object> attributes, String accessToken, String scopes) {

    Long githubId = toLong(attributes.get("id"));
        Object loginAttribute = attributes.get("login");
        String login = loginAttribute != null ? String.valueOf(loginAttribute) : null;

        Object nameAttribute = attributes.get("name");
        String name = nameAttribute != null && !String.valueOf(nameAttribute).isBlank()
            ? String.valueOf(nameAttribute)
            : login;

    String avatarUrl = attributes.get("avatar_url") != null
            ? String.valueOf(attributes.get("avatar_url"))
            : null;

    User user = userRepository.findByGithubId(githubId).orElseGet(User::new);

    user.setDisplayName(name);
    user.setAvatarUrl(avatarUrl);
    user.setAccessToken(encryptAccessToken(accessToken));
    user.setTokenScopes(scopes);

    return userRepository.save(user);
}


    @Transactional(readOnly = true)
    public User requiredById(UUID id){
        return userRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    public String decryptAccessToken(User user){
        return tokenEncryptor.decrypt(user.getAccessToken());
    }

    private String encryptAccessToken(String accessToken) {
        return tokenEncryptor.encrypt(accessToken);
    }

    private static Long toLong(Object value){
        if(value instanceof Number number) {
            return number.longValue();
        
        }
        return Long.parseLong(String.valueOf(value));
    }
}
    

