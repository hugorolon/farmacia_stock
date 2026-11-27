package py.com.prestosoftware.ui.helpers;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.net.URL;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

/**
 * Marca Unicosoft: logo completo (img/unicosoft-logo.png en el classpath) e icono de ventana,
 * que es el cuadro de la "U" recortado del mismo logo.
 */
public final class Marca {

	private static final String LOGO = "/img/unicosoft-logo.png";

	private static BufferedImage logo;
	private static BufferedImage icono;
	private static boolean cargado;

	private Marca() {
	}

	/** Logo completo en su tamano original; null si no se encuentra el recurso. */
	public static ImageIcon logo() {
		cargar();
		return logo == null ? null : new ImageIcon(logo);
	}

	/** Logo escalado al alto indicado, manteniendo la proporcion. */
	public static ImageIcon logo(int alto) {
		cargar();
		if (logo == null) {
			return null;
		}
		int ancho = Math.round(logo.getWidth() * (alto / (float) logo.getHeight()));
		return new ImageIcon(logo.getScaledInstance(ancho, alto, Image.SCALE_SMOOTH));
	}

	/** Icono de ventana (cuadro de la "U"); null si no se encuentra el recurso. */
	public static Image icono() {
		cargar();
		return icono;
	}

	private static synchronized void cargar() {
		if (cargado) {
			return;
		}
		cargado = true;
		try {
			URL url = Marca.class.getResource(LOGO);
			if (url == null) {
				return;
			}
			BufferedImage original = ImageIO.read(url);
			BufferedImage transparente = paraFondoOscuro(original);
			// el icono siempre sin las esquinas blancas; el logo segun el tema
			icono = recortarIcono(transparente);
			logo = com.formdev.flatlaf.FlatLaf.isLafDark() ? transparente : original;
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 * Variante del logo para fondo oscuro: el fondo claro queda transparente y el texto
	 * (azul oscuro / gris) pasa a claro, conservando el suavizado de los bordes.
	 */
	private static BufferedImage paraFondoOscuro(BufferedImage img) {
		int w = img.getWidth(), h = img.getHeight();
		int finCuadro = finDelCuadro(img);
		// fondo = pixeles claros conectados con el borde de la imagen (la "U" blanca del cuadro no se toca)
		boolean[] fondo = new boolean[w * h];
		java.util.ArrayDeque<int[]> pila = new java.util.ArrayDeque<>();
		for (int x = 0; x < w; x++) {
			pila.push(new int[] { x, 0 });
			pila.push(new int[] { x, h - 1 });
		}
		for (int y = 0; y < h; y++) {
			pila.push(new int[] { 0, y });
			pila.push(new int[] { w - 1, y });
		}
		while (!pila.isEmpty()) {
			int[] p = pila.pop();
			int x = p[0], y = p[1];
			if (x < 0 || y < 0 || x >= w || y >= h || fondo[y * w + x] || !esFondo(img.getRGB(x, y))) {
				continue;
			}
			fondo[y * w + x] = true;
			pila.push(new int[] { x + 1, y });
			pila.push(new int[] { x - 1, y });
			pila.push(new int[] { x, y + 1 });
			pila.push(new int[] { x, y - 1 });
		}
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		int azul = 0x2B3A8F;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int rgb = img.getRGB(x, y);
				int max = Math.max((rgb >> 16) & 0xff, Math.max((rgb >> 8) & 0xff, rgb & 0xff));
				int argb;
				if (x >= finCuadro) {
					// texto: claro, con opacidad segun lo oscuro que era (el subtitulo queda mas tenue)
					int a = Math.max(0, Math.min(255, (255 - max) * 255 / (255 - 40)));
					argb = (a << 24) | 0xEEF0F6;
				} else if (fondo[y * w + x]) {
					argb = 0;
				} else if (tocaFondo(fondo, w, h, x, y) && max > 150) {
					// borde suavizado del cuadro: azul con opacidad parcial
					int a = Math.max(0, Math.min(255, (255 - max) * 255 / (255 - 0x8F)));
					argb = (a << 24) | azul;
				} else {
					argb = rgb | 0xFF000000;
				}
				out.setRGB(x, y, argb);
			}
		}
		return out;
	}

	private static boolean tocaFondo(boolean[] fondo, int w, int h, int x, int y) {
		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -1; dx <= 1; dx++) {
				int nx = x + dx, ny = y + dy;
				if (nx >= 0 && ny >= 0 && nx < w && ny < h && fondo[ny * w + nx]) {
					return true;
				}
			}
		}
		return false;
	}

	/** Primera columna vacia despues del cuadro (donde empieza el texto). */
	private static int finDelCuadro(BufferedImage img) {
		boolean empezo = false;
		for (int x = 0; x < img.getWidth(); x++) {
			boolean vacia = true;
			for (int y = 0; y < img.getHeight() && vacia; y++) {
				vacia = esFondo(img.getRGB(x, y));
			}
			if (!vacia) {
				empezo = true;
			} else if (empezo) {
				return x;
			}
		}
		return img.getWidth();
	}

	/** Busca el cuadro de color en la parte izquierda del logo (lo que no es fondo claro). */
	private static BufferedImage recortarIcono(BufferedImage img) {
		// el cuadro termina en la primera columna vacia despues de empezar (luego viene el texto)
		int limiteX = img.getWidth();
		boolean empezo = false;
		for (int x = 0; x < img.getWidth(); x++) {
			boolean vacia = true;
			for (int y = 0; y < img.getHeight() && vacia; y++) {
				vacia = esFondo(img.getRGB(x, y));
			}
			if (!vacia) {
				empezo = true;
			} else if (empezo) {
				limiteX = x;
				break;
			}
		}
		int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = -1, maxY = -1;
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < limiteX; x++) {
				if (!esFondo(img.getRGB(x, y))) {
					minX = Math.min(minX, x);
					minY = Math.min(minY, y);
					maxX = Math.max(maxX, x);
					maxY = Math.max(maxY, y);
				}
			}
		}
		if (maxX < 0) {
			return img;
		}
		int lado = Math.max(maxX - minX, maxY - minY) + 1;
		lado = Math.min(lado, Math.min(img.getWidth() - minX, img.getHeight() - minY));
		return img.getSubimage(minX, minY, lado, lado);
	}

	private static boolean esFondo(int argb) {
		int a = (argb >>> 24) & 0xff, r = (argb >> 16) & 0xff, g = (argb >> 8) & 0xff, b = argb & 0xff;
		return a < 40 || (r > 225 && g > 225 && b > 225);
	}
}
