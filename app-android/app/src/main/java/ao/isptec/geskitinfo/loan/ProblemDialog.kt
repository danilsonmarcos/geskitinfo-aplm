package ao.isptec.geskitinfo.loan

import android.content.Context
import android.view.LayoutInflater
import androidx.appcompat.app.AlertDialog
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.Equipment
import ao.isptec.geskitinfo.databinding.DialogProblemBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Os mesmos nomes que o servidor aceita, com o texto a mostrar. */
enum class ProblemType(val label: Int) {
    NAO_LIGA(R.string.problema_nao_liga),
    DANO_FISICO(R.string.problema_dano),
    ACESSORIO_EM_FALTA(R.string.problema_acessorio),
    EQUIPAMENTO_EM_FALTA(R.string.problema_em_falta),
    OUTRO(R.string.problema_outro);

    companion object {
        fun label(context: Context, name: String): String =
            entries.find { it.name == name }?.let { context.getString(it.label) } ?: name
    }
}

/**
 * Ecrã 13: tipo e descrição do problema. [onSend] recebe os dados e uma função para dizer como correu:
 * null fecha a janela, uma mensagem mostra o erro sem perder o que foi escrito.
 */
fun Context.askProblem(equipment: Equipment, onSend: (type: String, text: String, done: (String?) -> Unit) -> Unit) {
    val binding = DialogProblemBinding.inflate(LayoutInflater.from(this))
    binding.type.setSimpleItems(ProblemType.entries.map { getString(it.label) }.toTypedArray())
    val dialog = MaterialAlertDialogBuilder(this)
        .setTitle(getString(R.string.problema_em, equipment.code))
        .setView(binding.root)
        .setPositiveButton(R.string.enviar, null) // definido abaixo, para não fechar com dados inválidos
        .setNegativeButton(R.string.fechar, null)
        .show()
    val send = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
    send.setOnClickListener {
        val type = ProblemType.entries.find { getString(it.label) == binding.type.text.toString() }
        val text = binding.description.text.toString().trim()
        binding.typeLayout.error = getString(R.string.erro_tipo_problema).takeIf { type == null }
        binding.descriptionLayout.error = getString(R.string.erro_descricao).takeIf { text.isEmpty() }
        if (type == null || text.isEmpty()) return@setOnClickListener
        send.isEnabled = false
        onSend(type.name, text) { error ->
            send.isEnabled = true
            if (error == null) dialog.dismiss() else binding.descriptionLayout.error = error
        }
    }
}
