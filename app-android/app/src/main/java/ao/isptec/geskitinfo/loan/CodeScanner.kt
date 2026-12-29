package ao.isptec.geskitinfo.loan

import android.app.Activity
import android.widget.Toast
import ao.isptec.geskitinfo.R
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Lê um QR com o leitor da Google, que abre a câmara por nós: a app não precisa dessa permissão.
 * Se o leitor não existir no telemóvel, avisa-se e continua a poder escrever-se o código.
 */
fun Activity.scanCode(onRead: (String) -> Unit) {
    val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
    // Sem ligar as respostas ao ecrã: essas perdem-se quando a câmara passa para a frente
    GmsBarcodeScanning.getClient(this, options).startScan()
        .addOnSuccessListener { if (!isDestroyed) onRead(it.rawValue.orEmpty()) }
        .addOnFailureListener { Toast.makeText(this, R.string.leitor_indisponivel, Toast.LENGTH_LONG).show() }
}
