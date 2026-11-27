package py.com.prestosoftware.ui.helpers;

import java.awt.Color;
import java.awt.Component;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;

public class CellRendererOperaciones extends DefaultTableCellRenderer {
 
	private static final long serialVersionUID = 1L;

	public CellRendererOperaciones() {
        super();
    }
    
    public void setValue(Object value) {
    	SimpleDateFormat sdf=new SimpleDateFormat("dd/mm/yyyy");
        if ((value != null) && ((value instanceof Integer) || (value instanceof Long))) {
            setHorizontalAlignment(SwingConstants.RIGHT);
            Number numberValue = (Number) value;
            NumberFormat nf = NumberFormat.getNumberInstance(Locale.getDefault());
            nf.setMaximumFractionDigits(0);
            nf.setMinimumFractionDigits(0);
            value = nf.format(numberValue.longValue());
        } else if (value instanceof Double || value instanceof BigDecimal) {
                setHorizontalAlignment(SwingConstants.RIGHT);               
                DecimalFormatSymbols simbolo=new DecimalFormatSymbols();
        	    simbolo.setDecimalSeparator(',');
        	    simbolo.setGroupingSeparator('.');
        	    DecimalFormat formateador = new DecimalFormat("###,###.###",simbolo); 
        	    value= formateador.format(value);
            } else if (value instanceof Date) {
                setHorizontalAlignment(SwingConstants.CENTER);               
                value= sdf.format(value);
            }
        else if (value instanceof String) {
                setHorizontalAlignment(SwingConstants.LEFT);
            }
        super.setValue(value);
    }
    
    public Component getTableCellRendererComponent(JTable table, Object value,boolean isSelected, boolean hasFocus, int row, int column) {
    	if (row < 0) {
    		// usado como renderer del encabezado de la tabla
    		JLabel h = (JLabel) super.getTableCellRendererComponent(table, value, false, false, row, column);
    		h.setOpaque(true);
    		h.setBackground(Tema.AZUL);
    		h.setForeground(java.awt.Color.WHITE);
    		h.setFont(new java.awt.Font(Tema.FUENTE, java.awt.Font.BOLD, 13));
    		return h;
    	}
    	setForeground(null);
    	if ((row % 2) == 0) {
            super.setBackground(Tema.fondoTabla());
    	} else { 
            super.setBackground(Tema.FILA_ALTERNA);
    	}
    	JLabel label = (JLabel)super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
        label.setFont(new java.awt.Font("Segoe UI", 0, 14));
        
        return label;
    }
}
