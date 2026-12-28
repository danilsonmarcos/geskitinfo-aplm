package ao.isptec.geskitinfo.exceptions

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.ErrorResponse
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/** Formato único de todos os erros da API. */
data class ErrorDto(val erro: String, val mensagem: String, val campo: String? = null)

@RestControllerAdvice
class ApiExceptionHandler {

    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(ApiException::class)
    fun handleApi(e: ApiException): ResponseEntity<ErrorDto> =
        ResponseEntity.status(e.code.status).body(ErrorDto(e.code.name, e.message!!, e.field))

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadable(e: HttpMessageNotReadableException): ResponseEntity<ErrorDto> =
        handleApi(ApiException(ErrorCode.DADOS_INVALIDOS, message = "O corpo do pedido não é JSON válido."))

    @ExceptionHandler(Exception::class)
    fun handleOther(e: Exception): ResponseEntity<ErrorDto> {
        // Erros do próprio Spring (404, 405, 415...) já trazem o estado HTTP certo
        if (e is ErrorResponse) {
            val name = HttpStatus.resolve(e.statusCode.value())?.name ?: "ERRO_HTTP"
            return ResponseEntity.status(e.statusCode).headers(e.headers)
                .body(ErrorDto(name, "Pedido não suportado."))
        }
        log.error("Erro inesperado", e)
        return ResponseEntity.internalServerError().body(ErrorDto("ERRO_INTERNO", "Erro interno do servidor."))
    }
}
