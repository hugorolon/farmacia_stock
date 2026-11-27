package py.com.prestosoftware.licencia;

import java.time.LocalDate;

/**
 * Contenido (ya verificado) de un archivo de licencia.
 *
 * @param cliente   nombre del cliente al que se emitió la licencia
 * @param emitida   fecha de emisión
 * @param vence     último día en que el sistema permite operar normalmente
 * @param maquina   identificador de máquina al que está atada (null = cualquier máquina)
 * @param diasAviso días antes del vencimiento en que se empieza a avisar
 */
public record Licencia(String cliente, LocalDate emitida, LocalDate vence, String maquina, int diasAviso) {
}
