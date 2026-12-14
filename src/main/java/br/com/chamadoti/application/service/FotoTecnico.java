package br.com.chamadoti.application.service;

import br.com.chamadoti.domain.exception.RegraNegocioException;
import br.com.chamadoti.domain.usuario.Perfil;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Base64;
import javax.imageio.ImageIO;

/** Decodifica antes de persistir, limita dimensões e remove metadados do original. */
final class FotoTecnico {
    private FotoTecnico() {}
    static String normalizar(String valor, Perfil perfil) {
        if(valor==null||valor.isBlank())return null;
        if(perfil!=Perfil.TECNICO)throw new RegraNegocioException("A foto está disponível para o perfil Técnico.");
        if(valor.length()>1400000||!(valor.startsWith("data:image/png;base64,")||valor.startsWith("data:image/jpeg;base64,")))
            throw invalida();
        try {
            byte[] bytes=Base64.getDecoder().decode(valor.substring(valor.indexOf(',')+1));
            if(bytes.length>1024*1024)throw new RegraNegocioException("A foto deve ter no máximo 1 MB.");
            try(var input=ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                var leitores=ImageIO.getImageReaders(input);
                if(!leitores.hasNext())throw invalida();
                var leitor=leitores.next();
                try {
                    leitor.setInput(input,true,true);
                    String formato=leitor.getFormatName();
                    if(!formato.equalsIgnoreCase("png")&&!formato.equalsIgnoreCase("jpeg"))throw invalida();
                    int largura=leitor.getWidth(0),altura=leitor.getHeight(0);
                    if(largura<1||altura<1||largura>4096||altura>4096||(long)largura*altura>8000000)
                        throw new RegraNegocioException("Use uma foto de até 4096 pixels por lado e 8 megapixels.");
                    var original=leitor.read(0);
                    var foto=new BufferedImage(256,256,BufferedImage.TYPE_INT_RGB);
                    var g=foto.createGraphics();
                    try {
                        g.setColor(Color.WHITE);g.fillRect(0,0,256,256);
                        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                        int lado=Math.min(largura,altura),x=(largura-lado)/2,y=(altura-lado)/2;
                        g.drawImage(original,0,0,256,256,x,y,x+lado,y+lado,null);
                    } finally {g.dispose();}
                    var output=new ByteArrayOutputStream();ImageIO.write(foto,"jpeg",output);
                    String resultado="data:image/jpeg;base64,"+Base64.getEncoder().encodeToString(output.toByteArray());
                    if(resultado.length()>100000)throw invalida();
                    return resultado;
                } finally {leitor.dispose();}
            }
        } catch(IOException|IllegalArgumentException e) {throw invalida();}
    }
    private static RegraNegocioException invalida(){return new RegraNegocioException("Selecione uma imagem JPG ou PNG válida de até 1 MB.");}
}
