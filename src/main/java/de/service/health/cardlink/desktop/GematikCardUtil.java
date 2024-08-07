package de.incentergy.cardterminal.smartcard;

import jakarta.xml.bind.DatatypeConverter;

import javax.smartcardio.Card;
import javax.smartcardio.CardChannel;
import javax.smartcardio.CardException;
import javax.smartcardio.CardTerminal;
import javax.smartcardio.CommandAPDU;
import javax.smartcardio.ResponseAPDU;
import javax.smartcardio.TerminalFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.logging.Logger;

public class GematikCardUtil {

    private static Logger log = Logger.getLogger(GematikCardUtil.class.getName());

    public enum GematikCardType {
        EGK("D2760001448000"), //from gemSpec_eGK_ObjSys_G2_1_V4.7.1.pdf
        GSMC_KT("D2760001448003"); //from gemSpec_gSMC-KT_ObjSys_G2_1_V4.3.0.pdf

        private final String aid;

        GematikCardType(final String aid) {
            this.aid = aid;
        }

        public static GematikCardType getCardTypeByAid(final String aid) {
            return Arrays.stream(GematikCardType.values()).filter(t -> t.aid.equalsIgnoreCase(aid)).findFirst().orElse(null);
        }

        public static GematikCardType getCardTypeByAids(final List<String> aids) {
            return aids.stream().filter(aid -> GematikCardType.getCardTypeByAid(aid) != null).findFirst().map(GematikCardType::getCardTypeByAid).orElse(null);
        }
    }

    public static List<String> getApplicationIdentifiersFromCard(CardChannel channel) throws CardException {
        List<String> result = new ArrayList<>();
        //Gemäß der Gematik Spezifikationen, enthalten die SmartCards EF.DIR Dateien, Welche die AIDs der SmartCard beinhalten.
        //Die AIDs sind von der Gematik eindeutig für die unterschiedlichen Applikationen spezifiziert,
        // so dass man darüber ermitteln kann, welcher Kartentyp im Leser ist.
        // Die EF.DIR Datei besteht aus Records und wird daher mit Read Record gelesen (und nicht Read Binary)


        //Die Bedeutung der einzelnen APDUs findet man in gemSpec_COS_V3.14.0.pdf
        ResponseAPDU commandResponse;
        commandResponse = channel.transmit(new CommandAPDU(HexFormat.of().parseHex("00A4000C023F00"))); //select MF (not neccessary)
        commandResponse = channel.transmit(new CommandAPDU(HexFormat.of().parseHex("00A40204022F0000"))); //select EF.DIR with FCP data

        int recordPointer = 0;
        do {
            commandResponse = channel.transmit(new CommandAPDU(HexFormat.of().parseHex("00B2" + String.format("%02X", ++recordPointer) + "0400"))); //read record(!)
            if (commandResponse.getSW() == 0x9000) {
                String applicationIdentifierWithHeaderInfo = DatatypeConverter.printHexBinary(commandResponse.getData());
                result.add(applicationIdentifierWithHeaderInfo.substring(8));
            }
        } while (commandResponse.getSW() == 0x9000);
        return result;
    }

    public static CardTerminal findCardTerminalFor(final GematikCardType gematikCardType) throws CardException {
        TerminalFactory factory = TerminalFactory.getDefault();
        List<CardTerminal> terminals;
        terminals = factory.terminals().list();
        log.fine("Terminals: " + terminals);

        for (int i = 0; i < terminals.size(); i++) {
            CardTerminal cardTerminal = terminals.get(i);
            Card card = cardTerminal.connect("T=1");
            CardChannel basicChannel = card.getBasicChannel();
            List<String> identifiersFromCard = getApplicationIdentifiersFromCard(basicChannel);
            basicChannel.close();
            card.disconnect(true);
            if (gematikCardType == GematikCardType.getCardTypeByAids(identifiersFromCard)) {
                return cardTerminal;
            }
        }
        return null;
    }

}
