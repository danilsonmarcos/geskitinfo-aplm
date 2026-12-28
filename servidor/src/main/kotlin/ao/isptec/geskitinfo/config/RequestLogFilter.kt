package ao.isptec.geskitinfo.config

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

/** Uma linha de log por pedido. Não regista corpos nem cabeçalhos, que levam palavras-passe e sessões. */
@Component
class RequestLogFilter : OncePerRequestFilter() {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val start = System.nanoTime()
        try {
            chain.doFilter(request, response)
        } finally {
            val ms = (System.nanoTime() - start) / 1_000_000
            log.info("{} {} -> {} ({} ms)", request.method, request.requestURI, response.status, ms)
        }
    }
}
