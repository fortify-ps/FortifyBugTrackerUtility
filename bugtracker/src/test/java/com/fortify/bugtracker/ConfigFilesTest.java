/*******************************************************************************
 * (c) Copyright 2020 Micro Focus or one of its affiliates, a Micro Focus company
 * 
 * Permission is hereby granted, free of charge, to any person obtaining a 
 * copy of this software and associated documentation files (the 
 * "Software"), to deal in the Software without restriction, including without 
 * limitation the rights to use, copy, modify, merge, publish, distribute, 
 * sublicense, and/or sell copies of the Software, and to permit persons to 
 * whom the Software is furnished to do so, subject to the following 
 * conditions:
 * 
 * The above copyright notice and this permission notice shall be included 
 * in all copies or substantial portions of the Software.
 * 
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY 
 * KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE 
 * WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR 
 * PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE 
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, 
 * DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF 
 * CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN 
 * CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS 
 * IN THE SOFTWARE.
 ******************************************************************************/
package com.fortify.bugtracker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FilenameFilter;
import java.lang.annotation.Annotation;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.UUID;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedHashMap;
import jakarta.xml.soap.MessageFactory;
import jakarta.xml.soap.SOAPMessage;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.config.DefaultConfiguration;
import org.apache.logging.log4j.core.impl.Log4jLogEvent;
import org.apache.logging.log4j.core.layout.PatternLayout;
import org.apache.logging.log4j.message.SimpleMessage;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.springframework.context.support.GenericApplicationContext;

import com.fortify.bugtracker.tgt.archer.connection.ArcherBasicRestConnection.SoapProvider;
import com.fortify.bugtracker.tgt.file.processor.FileTargetProcessorSubmitIssues;
import com.fortify.processrunner.context.Context;
import com.fortify.processrunner.processor.IProcessor.Phase;
import com.fortify.util.log4j.LogMaskingHelper;
import com.fortify.util.spring.SpringContextUtil;
import com.fortify.util.spring.expression.TemplateExpression;
import com.fortify.util.spring.expression.helper.DefaultExpressionHelper;

/**
 * Tests configuration loading and the runtime integrations used by those configurations.
 * @author Ruud Senden
 *
 */
public class ConfigFilesTest {
	@Rule
	public final TemporaryFolder temporaryFolder = new TemporaryFolder();

	@Test
	public void testConfigFiles() {
		String[] files = new File("config").list(new FilenameFilter() {
			public boolean accept(File dir, String name) {
				return name.endsWith(".xml");
			}
		});
		for ( String file : files ) {
			GenericApplicationContext ctx = SpringContextUtil.loadApplicationContextFromFiles(true, "config/"+file);
			System.out.println(ctx+": "+Arrays.asList(ctx.getBeanDefinitionNames()));
		}
	}

	@Test
	public void testLogMaskingWithoutPackageScanning() {
		UUID mask = LogMaskingHelper.add(message -> message.replace("synthetic-value", "[hidden]"));
		try {
			PatternLayout layout = PatternLayout.newBuilder()
					.withConfiguration(new DefaultConfiguration())
					.withPattern("%mm")
					.build();
			Log4jLogEvent event = Log4jLogEvent.newBuilder()
					.setLevel(Level.INFO)
					.setMessage(new SimpleMessage("synthetic-value"))
					.build();
			assertEquals("[hidden]", layout.toSerializable(event));
		} finally {
			LogMaskingHelper.remove(mask);
		}
	}

	@Test
	public void testGroupedCsvExport() throws Exception {
		File output = temporaryFolder.newFile("grouped.csv");
		FileTargetProcessorSubmitIssues processor = new FileTargetProcessorSubmitIssues();
		processor.setGroupTemplateExpression(DefaultExpressionHelper.get().parseTemplateExpression(output.getAbsolutePath()));
		LinkedHashMap<String, TemplateExpression> fields = new LinkedHashMap<>();
		fields.put("name", DefaultExpressionHelper.get().parseTemplateExpression("comma, and \"quote\""));
		processor.setFields(fields);
		Context context = new Context();
		assertTrue(processor.process(Phase.PRE_PROCESS, context));
		try {
			context.put("CurrentVulnerability", "first");
			assertTrue(processor.process(Phase.PROCESS, context));
			context.put("CurrentVulnerability", "second");
			assertTrue(processor.process(Phase.PROCESS, context));
			assertEquals(0, output.length());
		} finally {
			assertTrue(processor.process(Phase.POST_PROCESS, context));
		}
		assertEquals("name\n\"comma, and \"\"quote\"\"\"\n\"comma, and \"\"quote\"\"\"\n",
				Files.readString(output.toPath()));
	}

	@Test
	public void testArcherSoapProviderRoundTrip() throws Exception {
		SOAPMessage message = MessageFactory.newInstance().createMessage();
		message.getSOAPBody().addChildElement("value", "test", "urn:test")
				.addTextNode("synthetic <&> value");
		SoapProvider provider = new SoapProvider();
		Annotation[] annotations = new Annotation[0];
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		provider.writeTo(message, SOAPMessage.class, SOAPMessage.class, annotations,
				MediaType.TEXT_XML_TYPE, new MultivaluedHashMap<>(), output);
		SOAPMessage restored = provider.readFrom(SOAPMessage.class, SOAPMessage.class, annotations,
				MediaType.TEXT_XML_TYPE, new MultivaluedHashMap<>(),
				new ByteArrayInputStream(output.toByteArray()));
		assertEquals("synthetic <&> value", restored.getSOAPBody().getTextContent());
	}
}
