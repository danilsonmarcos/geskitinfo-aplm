package ao.isptec.geskitinfo.order.dto

import ao.isptec.geskitinfo.order.domain.ProblemType
import java.time.Instant

/** [versao] é a lista que o solicitante conferiu; se mudou entretanto, tem de a conferir de novo. */
data class PickupRequest(val versao: Int? = null)

data class ProblemRequest(val equipamento: String? = null, val tipo: String? = null, val descricao: String? = null)

data class ProblemDto(
    val equipamento: String,
    val tipo: ProblemType,
    val descricao: String,
    val autor: String,
    val data: Instant,
)
