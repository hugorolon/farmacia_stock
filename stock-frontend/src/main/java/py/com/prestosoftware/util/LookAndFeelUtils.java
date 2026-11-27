package py.com.prestosoftware.util;

import javax.swing.JOptionPane;
import javax.swing.UIManager;

public class LookAndFeelUtils {

    /** Antes ponia el estilo de Windows; ahora deja el tema de la aplicacion (Tema). */
    public static void setWindowsLookAndFeel() {
        try {
            py.com.prestosoftware.ui.helpers.Tema.aplicar();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(
                    null,
                    ConstMessagesEN.Messages.WINDOWS_STYLE_LOADING_ERROR_MESSAGE + e,
                    ConstMessagesEN.Messages.ALERT_TILE,
                    JOptionPane.ERROR_MESSAGE);
        }
    }

}
