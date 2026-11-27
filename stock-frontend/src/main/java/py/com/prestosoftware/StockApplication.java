package py.com.prestosoftware;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import java.util.TimeZone;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.converter.xml.Jaxb2RootElementHttpMessageConverter;
import org.springframework.http.converter.xml.MappingJackson2XmlHttpMessageConverter;
import org.springframework.web.client.RestTemplate;


import py.com.prestosoftware.client.LicenciaApiClient;
import py.com.prestosoftware.client.LicenciaApiClient.EstadoLicencia;
import py.com.prestosoftware.client.LicenciaInterceptor;
import py.com.prestosoftware.ui.main.MainController;
import py.com.prestosoftware.ui.main.StartupSplash;

@SpringBootApplication
@EnableAutoConfiguration
@ComponentScan
public class StockApplication  {

	private static final Logger LOGGER=LoggerFactory.getLogger(StockApplication.class);

	@Bean
	public RestTemplate restTemplate() {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(5000);
		requestFactory.setReadTimeout(120000);
		RestTemplate restTemplate = new RestTemplate(requestFactory);
		// jasperreports trae jackson-dataformat-xml al classpath y RestTemplate prioriza XML sobre JSON.
		// En XML los null viajan como elementos vacíos ("" u objetos sin id), lo que rompe el backend.
		// Forzamos JSON en todas las llamadas.
		restTemplate.getMessageConverters().removeIf(c -> c instanceof MappingJackson2XmlHttpMessageConverter
				|| c instanceof Jaxb2RootElementHttpMessageConverter);
		// Fechas sin zona ("2026-11-12") se interpretan en hora local, no en UTC
		// (en UTC quedaban un día antes al mostrarlas en Paraguay).
		restTemplate.getMessageConverters().stream()
				.filter(c -> c instanceof MappingJackson2HttpMessageConverter)
				.forEach(c -> ((MappingJackson2HttpMessageConverter) c).getObjectMapper().setTimeZone(TimeZone.getDefault()));
		// Avisa al usuario cuando el backend rechaza una operación por licencia vencida o inválida.
		restTemplate.getInterceptors().add(new LicenciaInterceptor());
		return restTemplate;
	}
	
	public static void main(String[] args) {
		// Spring fija java.awt.headless recién en run(); la ventana de carga se abre antes.
		System.setProperty("java.awt.headless", "false");
		// estilo visual antes de crear cualquier ventana
		py.com.prestosoftware.ui.helpers.Tema.aplicar();
		StartupSplash splash = StartupSplash.show();
		try {
			ConfigurableApplicationContext context = new SpringApplicationBuilder(StockApplication.class)
					.web(WebApplicationType.NONE)
					.headless(false)
					.run(args);
			splash.setEstado("Verificando licencia...");
			EstadoLicencia licencia = consultarLicencia(context);
			splash.setEstado("Abriendo la pantalla principal...");
			MainController mainMenuController = context.getBean(MainController.class);
			mainMenuController.prepareAndOpenFrame();
			LOGGER.info("Aplicación iniciada");
			splash.close();
			avisarLicencia(licencia);
		} catch (RuntimeException e) {
			LOGGER.error("Error al iniciar la aplicación", e);
			splash.close();
			JOptionPane.showMessageDialog(null,
					"No se pudo iniciar la aplicación.\n" + e.getMessage(),
					"Error al iniciar", JOptionPane.ERROR_MESSAGE);
			System.exit(1);
		} finally {
			splash.close();
		}
	}

	private static EstadoLicencia consultarLicencia(ConfigurableApplicationContext context) {
		try {
			return context.getBean(LicenciaApiClient.class).estado();
		} catch (RuntimeException e) {
			// Backend no disponible o versión sin licencias: no se bloquea el inicio por esto.
			LOGGER.warn("No se pudo consultar el estado de la licencia: {}", e.getMessage());
			return null;
		}
	}

	private static void avisarLicencia(EstadoLicencia licencia) {
		if (licencia == null || licencia.esValida()) {
			return;
		}
		String mensaje = licencia.mensaje();
		if (!licencia.permiteEscritura() && licencia.maquinaId() != null) {
			mensaje += "\n\nID de este equipo: " + licencia.maquinaId();
		}
		int tipo = licencia.permiteEscritura() ? JOptionPane.WARNING_MESSAGE : JOptionPane.ERROR_MESSAGE;
		String texto = mensaje;
		SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, texto, "Licencia", tipo));
	}
}