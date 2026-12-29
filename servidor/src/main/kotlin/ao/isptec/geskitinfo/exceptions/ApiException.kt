package ao.isptec.geskitinfo.exceptions

import org.springframework.http.HttpStatus

/** Códigos de erro da API (Tabela 3 do relatório). */
enum class ErrorCode(val status: HttpStatus, val message: String) {
    DADOS_INVALIDOS(HttpStatus.BAD_REQUEST, "Campo em falta ou com formato errado."),
    EMAIL_EXISTE(HttpStatus.CONFLICT, "O email já tem conta."),
    CREDENCIAIS_INVALIDAS(HttpStatus.UNAUTHORIZED, "Email ou palavra-passe errados."),
    CONTA_BLOQUEADA(HttpStatus.LOCKED, "Conta bloqueada por 15 minutos após 5 falhas de login."),
    SESSAO_INVALIDA(HttpStatus.UNAUTHORIZED, "Sessão inexistente ou expirada."),
    TOKEN_GOOGLE_INVALIDO(HttpStatus.UNAUTHORIZED, "O token da Google não é válido."),
    GOOGLE_INDISPONIVEL(HttpStatus.SERVICE_UNAVAILABLE, "Não foi possível contactar a Google. Tente mais tarde."),
    EMAIL_NAO_INSTITUCIONAL(HttpStatus.FORBIDDEN, "Use uma conta Google com o email @isptec.co.ao."),
    DEPARTAMENTO_NECESSARIO(HttpStatus.CONFLICT, "Primeiro acesso: escolha o departamento."),
    PEDIDO_INEXISTENTE(HttpStatus.NOT_FOUND, "Pedido desconhecido."),
    PEDIDO_EXPIRADO(HttpStatus.CONFLICT, "O pedido expirou: não foi levantado em 10 minutos."),
    PEDIDO_CANCELADO(HttpStatus.CONFLICT, "O pedido foi cancelado."),
    JA_LEVANTADO(HttpStatus.CONFLICT, "O pedido já foi levantado."),
    NAO_LEVANTADO(HttpStatus.CONFLICT, "O pedido ainda não foi levantado."),
    JA_DEVOLVIDO(HttpStatus.CONFLICT, "O pedido já foi devolvido."),
    VERSAO_ALTERADA(HttpStatus.CONFLICT, "A lista de equipamentos mudou. Confira-a de novo."),
    EQUIP_INEXISTENTE(HttpStatus.NOT_FOUND, "Equipamento desconhecido."),
    EQUIP_INDISPONIVEL(HttpStatus.CONFLICT, "O equipamento não está disponível."),
    EQUIP_NAO_AVARIADO(HttpStatus.CONFLICT, "O equipamento não está avariado."),
    SEM_PERMISSAO(HttpStatus.FORBIDDEN, "O perfil não tem autorização para esta operação."),
}

class ApiException(
    val code: ErrorCode,
    val field: String? = null,
    message: String = code.message,
) : RuntimeException(message)
