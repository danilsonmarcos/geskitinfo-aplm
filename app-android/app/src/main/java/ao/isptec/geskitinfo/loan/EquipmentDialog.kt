package ao.isptec.geskitinfo.loan

import android.content.Context
import android.widget.LinearLayout
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.Equipment
import ao.isptec.geskitinfo.ui.addSection
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Ecrã 08: detalhes de um equipamento, com um botão opcional para o que se pode fazer com ele. */
fun Context.showEquipment(equipment: Equipment, actionLabel: Int = 0, action: (() -> Unit)? = null) {
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val margin = (20 * resources.displayMetrics.density).toInt()
        setPadding(margin, margin / 2, margin, 0)
        addSection(
            equipment.type,
            listOf(
                getString(R.string.marca_modelo) to "${equipment.brand} ${equipment.model}",
                getString(R.string.num_serie) to equipment.serial,
                getString(R.string.acessorios) to equipment.accessories,
                getString(R.string.estado) to equipment.status,
            ),
        )
    }
    val dialog = MaterialAlertDialogBuilder(this)
        .setTitle(equipment.code)
        .setView(content)
        .setNegativeButton(R.string.fechar, null)
    if (action != null) dialog.setPositiveButton(actionLabel) { _, _ -> action() }
    dialog.show()
}
