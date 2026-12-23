package devPilot.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.user.OAuth2User;


@Configuration
@EnableWebSecurity
public class SecurityConfig {

  private final AuthenticationSuccessHandler oAuth2SuccessHandler;
  private final AuthenticationFailureHandler oauth2FailureHandler ;
  private final OAuth2UserService<OAuth2UserRequest, OAuth2User> gitHubOAuth2UserService;

  public SecurityConfig(AuthenticationSuccessHandler oAuth2SuccessHandler,
      AuthenticationFailureHandler oauth2FailureHandler,
      OAuth2UserService<OAuth2UserRequest, OAuth2User> gitHubOAuth2UserService) {
    this.oAuth2SuccessHandler = oAuth2SuccessHandler;
    this.oauth2FailureHandler = oauth2FailureHandler;
    this.gitHubOAuth2UserService = gitHubOAuth2UserService;
  }

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        .cors(Customizer.withDefaults())
        .csrf(csrf -> csrf.disable())
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/auth/login-url",
            "/oauth2/**",
            "/login/oauth2/**",
            "/error")
            .permitAll()
            .requestMatchers(HttpMethod.OPTIONS,"/**").permitAll()
            .requestMatchers("/api/**").authenticated()
            .anyRequest().permitAll())
            .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .oauth2Login(oauth -> oauth
                .userInfoEndpoint(userInfo -> userInfo
                  .userService(gitHubOAuth2UserService)
                )
              .successHandler(oAuth2SuccessHandler)
              .failureHandler(oauth2FailureHandler)
            )
            .logout(logout -> logout
              .logoutUrl("/api/auth/logout")
              .logoutSuccessHandler((request, response, authentication) ->
                response.setStatus(HttpStatus.NO_CONTENT.value()))
              .invalidateHttpSession(true)
              .clearAuthentication(true)
              .deleteCookies("DEVPILOT_SESSION"));


        return http.build();

             
      }
          @Bean 
          AuthenticationSuccessHandler oAuth2SuccessHandler(
            @Value("${app.frontend.url}") String frontendUrl){
              SimpleUrlAuthenticationSuccessHandler handler = new SimpleUrlAuthenticationSuccessHandler();
              handler.setDefaultTargetUrl(frontendUrl + "/auth/callback");
              handler.setAlwaysUseDefaultTargetUrl(true);
              return handler ;

            }
          
            @Bean
            AuthenticationFailureHandler oauth2FailureHandler(
              @Value("${app.frontend.url}") String frontendUrl){
                SimpleUrlAuthenticationFailureHandler handler = new SimpleUrlAuthenticationFailureHandler();
                handler.setDefaultFailureUrl(frontendUrl + "/login?error=auth_failed");
                return handler;
            }
}
