package alphaben.irc;

import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.concurrent.TimeUnit;

public class IrcClient 
{
    static final int STATUS_ERROR           = -1;
    static final int STATUS_CONNECTED       = 0;
    static final int STATUS_DISCONNECTED    = 1;
 
    int         status = -1;
    Socket      sock = null;
    String      data = "";
    String      name = "";
    List<String> joinedChannels = new ArrayList<>();
    
    
    
 void doAuthentaction()
    {
        try {
         
                 
            String pass = String.format("PASS %s\r\n", GlobalConfig.SERVER_PASS);
            String nick = String.format("NICK %s\r\n", name);
            String user = String.format("USER %s 0 * :%s\r\n", name, name);
            
            String join = "JOIN #room\r\n";
            
            String strAuth = "authentication : \n%s%s%s%s\n".formatted(pass , nick ,  user , join );
            insertData(strAuth);

            
            sendWithDelay(pass);
            sendWithDelay(nick);
            sendWithDelay(user);

            // Wait for server response, handle PING, 433, and detect welcome before JOIN
            long deadline = System.currentTimeMillis() + 5000;
            boolean ready = false;
            int nickRetries = 0;
            while (System.currentTimeMillis() < deadline) {
                int avail = sock.getInputStream().available();
                if (avail > 0) {
                    byte[] buf = GlobalConfig.recieve(sock, avail);
                    String response = new String(buf, StandardCharsets.UTF_8);
                    insertData("Server #>  %s".formatted(response));
                    for (String line : response.split("\r?\n")) {
                        if (line.startsWith("PING ")) {
                            String token = line.substring(5);
                            sendWithDelay("PONG " + token + "\r\n");
                            ready = true;
                        }
                        // 433 ERR_NICKNAMEINUSE - try alternative nick
                        if (line.contains(" 433 ")) {
                            nickRetries++;
                            String altNick = name + "_" + nickRetries;
                            insertData("Nick in use, trying: " + altNick);
                            sendWithDelay("NICK %s\r\n".formatted(altNick));
                        }
                        // 001 RPL_WELCOME means registration succeeded
                        if (line.contains(" 001 ")) {
                            ready = true;
                        }
                    }
                    if (ready) break;
                }
                TimeUnit.MILLISECONDS.sleep(50);
            }

            sendWithDelay(join);
           
     
            
        } catch (Exception ex) {
            Logger.getLogger(IrcClient.class.getName()).log(Level.SEVERE,  ex.getMessage());
        }
    
    
    }
 
// /**
//  *
//  * 
//  * @see this is a Constructor  
//  */
 
 
 /**
  * @see send the message into server and sleep a 2 
  * @param message  
  */
 
 private void sendWithDelay(String message) throws IOException, InterruptedException{
             byte[] payload   = message.getBytes(StandardCharsets.UTF_8);
             GlobalConfig.send(this.sock,payload);
            TimeUnit.MILLISECONDS.sleep(2);

 }
 
String serverAddress;
int    serverPort;

public IrcClient(String ServerAddress ,int port,String name)
{
    try
        {

           this.name = name ;
           this.serverAddress = ServerAddress;
           this.serverPort = port;
           sock = new Socket(ServerAddress, port);
           doAuthentaction();
           status = STATUS_CONNECTED;

        }catch(Exception ex)
        {
            sock = new Socket();
            data += GlobalConfig.ERR_CON_SERVER;
            status = STATUS_ERROR;
        }
}

public void reconnect()
{
    try
    {
        if(status == STATUS_CONNECTED)
            return;
        if(sock != null && !sock.isClosed()) {
            sock.close();
        }
        joinedChannels.clear();
        sock = new Socket(serverAddress, serverPort);
        insertData("\n----- Reconnecting ------");
        doAuthentaction();
        status = STATUS_CONNECTED;
    }
    catch(Exception ex)
    {
        sock = new Socket();
        insertData(GlobalConfig.ERR_CON_SERVER);
        status = STATUS_ERROR;
    }
}

/**
 * @since 1.0
 * disconnect the client 
 *  
 */
public void disconnect()
{
    try
    {
        if(status == STATUS_DISCONNECTED)
            return;
        if(status == STATUS_CONNECTED) {
            GlobalConfig.send(sock, "QUIT :Leaving\r\n".getBytes(StandardCharsets.UTF_8));
        }
        sock.close();
        data += "\n----- Disconnected ------";
        joinedChannels.clear();
        status = STATUS_DISCONNECTED;
    }
    catch(Exception ex)
    {
         System.out.println( ex.getMessage());
    }

}

/**
 * 
 * @param bytes 
 * send message to server 
 */
public void sendToServer(String bytes)
{
    if (status != STATUS_CONNECTED)
        return;
    try{
            GlobalConfig.send(sock, bytes.getBytes(StandardCharsets.UTF_8));
             insertData("Client > " + bytes);
            Thread.sleep(1);

    }
    catch(Exception ex)
    {
          status = STATUS_ERROR;
           insertData(GlobalConfig.SERVER_DISCONNECTED);
    }
}

/**
 * @retun String message received from the server   
*/
public String  receiveFromServer()
{
    try {
        
        if(status != STATUS_CONNECTED)
                return null;
        
        int  bufferSize =  sock.getInputStream().available();
        
        if(bufferSize <= 0) return null; 
     
         byte buff[] = GlobalConfig.recieve(sock, bufferSize);
         String result = new String(buff, StandardCharsets.UTF_8);

         for (String line : result.split("\r?\n")) {
             // Auto-respond to PING with PONG to maintain connection
             if (line.startsWith("PING ")) {
                 String token = line.substring(5);
                 try {
                     GlobalConfig.send(sock, ("PONG " + token + "\r\n").getBytes(StandardCharsets.UTF_8));
                 } catch (IOException ignored) {}
             }
             // Track channel membership from JOIN/PART confirmations
             if (line.contains(" JOIN ") || line.contains(" JOIN :")) {
                 String ch = line.substring(line.lastIndexOf("JOIN") + 4).trim();
                 if (ch.startsWith(":")) ch = ch.substring(1);
                 if (ch.startsWith("#") && !joinedChannels.contains(ch)) {
                     joinedChannels.add(ch);
                 }
             } else if (line.contains(" PART ")) {
                 String ch = line.substring(line.lastIndexOf("PART") + 4).trim();
                 if (ch.contains(" ")) ch = ch.substring(0, ch.indexOf(" "));
                 if (ch.startsWith(":")) ch = ch.substring(1);
                 joinedChannels.remove(ch);
             }
         }

         insertData("Server #>  %s".formatted(result));
         return result;
         
        } catch (Exception ex) {
            Logger.getLogger(IrcClient.class.getName()).log(Level.SEVERE, null, ex);
            return "Error";
        }
              
}

public String getData(){return data;}

public void insertData(String text)
{
        data += "\n" + text;
}

public String getClientName(){return name;}


public  String getStatusText()
{
    
    switch (status) {
        case -1 : return                    "Error";
        case STATUS_CONNECTED       :       return "Connected";
        case STATUS_DISCONNECTED    :       return "Disconnected";    
 }
    return "Undfined";
}
}
