package ca.bc.gov.mal.cirras.claims.controllers.async;

import java.util.Properties;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

import ca.bc.gov.mal.cirras.claims.services.utils.EmailUtils;
import jakarta.mail.internet.AddressException;

/**
 * Checks that a node with outbox polling disabled does not start the master task, and so does not
 * take part in the master election. Needs no database, mail server or Spring context.
 */
public class AsynchronousProcessesServiceTest {

	private AsynchronousProcessesService service;

	@After
	public void tearDown() {
		// Cancels the master task timer, if one was started.
		if (service != null) {
			service.stop();
		}
	}

	@Test
	public void testMasterTaskNotStartedWhenOutboxPollingDisabled() throws AddressException {

		Properties properties = createProperties();
		properties.setProperty(AsynchronousTimerTask.OUTBOX_POLLING_ENABLED_KEY, "false");

		RecordingMasterTask masterTask = new RecordingMasterTask(properties);
		service = createService(properties, masterTask);

		service.start();

		Assert.assertFalse("The master task must not start when outbox polling is disabled", masterTask.initialized);
	}

	@Test
	public void testMasterTaskStartedWhenOutboxPollingEnabled() throws AddressException {

		Properties properties = createProperties();
		properties.setProperty(AsynchronousTimerTask.OUTBOX_POLLING_ENABLED_KEY, "true");

		RecordingMasterTask masterTask = new RecordingMasterTask(properties);
		service = createService(properties, masterTask);

		service.start();

		Assert.assertTrue("The master task must start when outbox polling is enabled", masterTask.initialized);
	}

	@Test
	public void testMasterTaskStartedWhenOutboxPollingNotSet() throws AddressException {

		// Without the property, outbox polling defaults to enabled, as in AsyncMasterTask.
		Properties properties = createProperties();

		RecordingMasterTask masterTask = new RecordingMasterTask(properties);
		service = createService(properties, masterTask);

		service.start();

		Assert.assertTrue("The master task must start when outbox polling is not set", masterTask.initialized);
	}

	private static AsynchronousProcessesService createService(Properties properties, AsyncMasterTask masterTask) {
		AsynchronousProcessesService result = new AsynchronousProcessesService();
		result.setApplicationProperties(properties);
		result.setAsyncMasterTask(masterTask);
		return result;
	}

	// The properties the AsynchronousTimerTask constructor requires. Creating the mail session does
	// not connect to the mail server.
	private static Properties createProperties() {
		Properties result = new Properties();
		result.setProperty(EmailUtils.EMAIL_HOST_NAME_PROPERTY, "localhost");
		result.setProperty(EmailUtils.EMAIL_PORT_PROPERTY, "25");
		result.setProperty(AsynchronousTimerTask.EMAIL_FROM_ADDRESS_KEY, "from@example.com");
		result.setProperty(AsynchronousTimerTask.EMAIL_ERROR_TO_KEY, "admin@example.com");
		result.setProperty(AsynchronousTimerTask.ENVIRONMENT_KEY, "test");
		result.setProperty(AsyncMasterTask.EMAIL_SUBJECT_PROPERTY_KEY, "%environment% test subject");
		return result;
	}

	// Records whether the service started the task; never runs the master election.
	private static class RecordingMasterTask extends AsyncMasterTask {

		private boolean initialized;

		RecordingMasterTask(Properties properties) throws AddressException {
			super(properties);
		}

		@Override
		public void init() {
			initialized = true;
		}

		@Override
		public void run() {
			// Does nothing: the test must not call the FailOverService.
		}
	}
}
