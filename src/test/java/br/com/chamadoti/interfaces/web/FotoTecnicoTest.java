package br.com.chamadoti.interfaces.web;

import br.com.chamadoti.config.AplicacaoWeb;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes=AplicacaoWeb.class,properties="spring.datasource.url=jdbc:h2:mem:fotos;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test") @AutoConfigureMockMvc @Transactional
class FotoTecnicoTest {
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;
    private String imagem(int largura)throws Exception{
        var output=new ByteArrayOutputStream();ImageIO.write(new BufferedImage(largura,16,BufferedImage.TYPE_INT_RGB),"png",output);
        return "data:image/png;base64,"+Base64.getEncoder().encodeToString(output.toByteArray());
    }
    private Map<String,Object> entrada(String foto){
        var e=new HashMap<String,Object>();e.put("nome","Técnica com foto");e.put("email","foto@chamadoti.local");e.put("senha","ChamadoTI@2026");e.put("perfil","TECNICO");e.put("especialidade","Redes");e.put("foto",foto);return e;
    }
    @Test void criaPadronizaPersistePreservaSubstituiERemove()throws Exception{
        var r=mvc.perform(post("/api/usuarios").with(user("admin@chamadoti.local").roles("ADMIN")).contentType("application/json").content(json.writeValueAsString(entrada(imagem(32)))))
                .andExpect(status().isCreated()).andReturn();
        var u=json.readTree(r.getResponse().getContentAsString());long id=u.get("id").asLong();String foto=u.get("foto").asText();
        assertTrue(foto.startsWith("data:image/jpeg;base64,"));var img=ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(foto.substring(foto.indexOf(',')+1))));assertEquals(256,img.getWidth());assertEquals(256,img.getHeight());
        mvc.perform(get("/api/usuarios/"+id).with(user("admin@chamadoti.local").roles("ADMIN"))).andExpect(jsonPath("$.foto").value(foto));
        var update=new HashMap<String,Object>(Map.of("nome","Técnica editada","perfil","TECNICO","especialidade","Redes","ativo",true));
        mvc.perform(put("/api/usuarios/"+id).with(user("admin@chamadoti.local").roles("ADMIN")).contentType("application/json").content(json.writeValueAsString(update))).andExpect(status().isOk()).andExpect(jsonPath("$.foto").value(foto));
        update.put("foto",imagem(64));mvc.perform(put("/api/usuarios/"+id).with(user("admin@chamadoti.local").roles("ADMIN")).contentType("application/json").content(json.writeValueAsString(update))).andExpect(status().isOk()).andExpect(jsonPath("$.foto").isString());
        update.put("foto","");mvc.perform(put("/api/usuarios/"+id).with(user("admin@chamadoti.local").roles("ADMIN")).contentType("application/json").content(json.writeValueAsString(update))).andExpect(status().isOk()).andExpect(jsonPath("$.foto").isEmpty());
    }
    @Test void rejeitaArquivoInvalidoSvgEDimensoesExcessivas()throws Exception{
        for(String foto:List.of("data:image/jpeg;base64,bmFvLWVobS1pbWFnZW0=","data:image/svg+xml;base64,PHN2Zy8+",imagem(4097),"data:image/png;base64,"+Base64.getEncoder().encodeToString(new byte[1024*1024+1])))
            mvc.perform(post("/api/usuarios").with(user("admin@chamadoti.local").roles("ADMIN")).contentType("application/json").content(json.writeValueAsString(entrada(foto)))).andExpect(status().isUnprocessableEntity());
    }
    @Test void apenasAdministradorPodeCadastrarFoto()throws Exception{
        mvc.perform(post("/api/usuarios").with(user("tecnico@chamadoti.local").roles("TECNICO")).contentType("application/json").content(json.writeValueAsString(entrada(imagem(32))))).andExpect(status().isForbidden());
    }
}
