package ao.isptec.geskitinfo.config

import ao.isptec.geskitinfo.auth.SessionInterceptor
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class WebConfig(private val sessionInterceptor: SessionInterceptor) : WebMvcConfigurer {

    /** Tudo exige sessão, excepto o que é preciso antes de a ter. Rotas novas ficam protegidas por omissão. */
    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(sessionInterceptor)
            .addPathPatterns("/**")
            .excludePathPatterns("/departments", "/users", "/sessions", "/sessions/google", "/error")
    }
}
