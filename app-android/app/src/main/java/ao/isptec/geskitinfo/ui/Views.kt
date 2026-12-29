package ao.isptec.geskitinfo.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.Problem
import ao.isptec.geskitinfo.loan.ProblemType
import ao.isptec.geskitinfo.databinding.ViewRowBinding
import ao.isptec.geskitinfo.databinding.ViewSectionBinding

/** Acrescenta um cartão com título e linhas "legenda: valor". As linhas sem valor são omitidas. */
fun LinearLayout.addSection(title: String, rows: List<Pair<String, String?>>) {
    val inflater = LayoutInflater.from(context)
    val section = ViewSectionBinding.inflate(inflater, this, true)
    section.title.text = title
    for ((label, value) in rows) {
        if (value.isNullOrEmpty()) continue
        val row = ViewRowBinding.inflate(inflater, section.rows, true)
        row.label.text = label
        row.value.text = value
    }
}

/** Problemas relatados num pedido; não mostra nada se não houver. */
fun LinearLayout.addProblems(problems: List<Problem>) {
    if (problems.isEmpty()) return
    addSection(
        context.getString(R.string.seccao_problemas, problems.size),
        problems.map {
            "${it.equipment} · ${ProblemType.label(context, it.type)}" to "${it.description}\n${it.author}"
        },
    )
}

/** Etiqueta colorida; o texto diz sempre o estado, para não depender só da cor. */
fun TextView.showTag(state: String?, label: String? = state) {
    isVisible = state != null
    text = label
    val color = when (state) {
        "DEVOLVIDO", "ARQUIVADO", "NORMAL" -> R.color.salva
        "PENDENTE", "REPASSADO" -> R.color.laranja
        "ATRASADA" -> R.color.coral
        else -> R.color.creme
    }
    backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, color))
}

fun TextView.showError(message: String?) {
    text = message
    isVisible = message != null
}
