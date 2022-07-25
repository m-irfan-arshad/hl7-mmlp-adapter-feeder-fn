package com.functions;

import com.google.cloud.functions.HttpFunction;
import com.google.cloud.functions.HttpRequest;
import com.google.cloud.functions.HttpResponse;
import java.net.*;
import java.io.*;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import java.nio.charset.StandardCharsets;
import org.apache.commons.io.IOUtils;
import org.json.JSONObject;

public class MllpFeederFunction implements HttpFunction {

   private static final char END_OF_BLOCK = '\u001c';
   private static final char START_OF_BLOCK = '\u000b';
   private static final char CARRIAGE_RETURN = 13;

   private String projectId = "medtel-349114";
   private String bucketName = "hl7-raw-data";
   private String fileName;
        
  @Override
  public void service(HttpRequest request, HttpResponse response) throws Exception {

    String data = IOUtils.toString(request.getReader());
    JSONObject payload = new JSONObject(data);
    fileName = payload.getString("fileName");
    System.out.println("Transmitting file: " + fileName);

    // Create a socket to connect to server
    Socket socket = new Socket("34.136.213.111", 2575);
    System.out.println("Connected to Server");

    String rawData = downloadObjectIntoString(projectId, bucketName, fileName);
    //parse the raw data -- this works with .rtf but might need change for other file formats
    String HL7Message = rawData.substring(rawData.indexOf("MSH|^~"), rawData.length()-1).replace("\\\n", "\n").replace("\\\\", "\\");

    //System.out.println("Attempting to send send HL7 message:\n" + HL7Message);

    String[] lines = HL7Message.split("\n");
    StringBuffer testHL7MessageToTransmit = new StringBuffer();

    testHL7MessageToTransmit.append(START_OF_BLOCK);
    for(String line : lines){
      testHL7MessageToTransmit.append(line).append(CARRIAGE_RETURN);
    }
    testHL7MessageToTransmit.append(END_OF_BLOCK).append(CARRIAGE_RETURN);

    InputStream in = socket.getInputStream();
    OutputStream out = socket.getOutputStream();

    // Send the MLLP-wrapped HL7 message to the server
    out.write(testHL7MessageToTransmit.toString().getBytes());

    byte[] byteBuffer = new byte[200];
    in.read(byteBuffer);

    System.out.println("Received from Server: " + new String(byteBuffer));

    // Close the socket and its streams
    socket.close();
  }

  public static String downloadObjectIntoString(String projectId, String bucketName, String objectName) {
    Storage storage = StorageOptions.newBuilder().setProjectId(projectId).build().getService();
    byte[] content = storage.readAllBytes(bucketName, objectName);
    return(new String(content, StandardCharsets.UTF_8));
  }
}
