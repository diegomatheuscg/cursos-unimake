# 🔐 JWT com Spring Security — Guia de Estudo e Implementação

> **Tempo estimado:** ~1h30  
> **Projeto:** `demo` (o mesmo do Investimento)  
> **Pré-requisito:** projeto rodando e Postman instalado  

---

## 📖 PARTE 1 — Entendendo o Fluxo (20 min)

### A Analogia da Festa com Pulseira

```
┌──────────────┐    email + senha    ┌──────────────┐
│   CLIENTE    │ ──────────────────► │   SERVIDOR   │
│  (Postman)   │                     │  (Spring)    │
│              │ ◄────────────────── │              │
│              │    token JWT        │              │
└──────┬───────┘                     └──────┬───────┘
       │                                    │
       │   GET /api/investimento             │
       │   Authorization: Bearer <token>     │
       │ ──────────────────────────────────► │
       │                                    │
       │   ← 200 OK + dados                │
       │ ◄────────────────────────────────── │
```

1. **Bilheteria (login):** Você mostra email+senha → recebe a pulseira (token)
2. **Carimbo (signature):** A pulseira tem um carimbo secreto que só o servidor conhece
3. **Segurança na porta (filtro):** Em cada requisição, o segurança olha a pulseira, confere o carimbo e se não venceu
4. **Sem sessão:** O servidor NÃO guarda quem está logado. Ele só confere a assinatura

### As 3 Partes de um Token

```
eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJqb2FvQGdtYWlsLmNvbSIsImV4cCI6MTY5MDAwMDAwMH0.HsR1Tf...
├─── HEADER ────────┤├───────── PAYLOAD ─────────────────────────────┤├── SIGNATURE ──┤
```

| Parte | O que tem | Exemplo |
|-------|-----------|---------|
| **Header** | Algoritmo usado | `{"alg": "HS256", "typ": "JWT"}` |
| **Payload** | Dados do usuário (NÃO é criptografado, qualquer um lê!) | `{"sub": "joao@gmail.com", "exp": 1717705689}` |
| **Signature** | Hash feito com Header + Payload + chave secreta | garante que ninguém alterou o token |

> [!CAUTION]
> O payload NÃO é criptografado — é só codificado em Base64. **NUNCA** coloque senha dentro do token. Cole um token em [jwt.io](https://jwt.io) pra ver como qualquer pessoa consegue ler o conteúdo.

### Mapa das Classes

Essas são as 7 classes + 2 records que você vai criar, na ordem:

```mermaid
flowchart TD
    A["🔵 1. Usuario (entidade)"] --> B["🔵 2. UsuarioRepository"]
    B --> C["🟠 3. JwtTokenProvider"]
    C --> D["🟠 4. UsuarioService"]
    D --> E["🔴 5. JwtAuthFilter"]
    E --> F["🔴 6. SecurityConfig"]
    F --> G["🟢 7. AuthController"]
    G --> H["🟢 LoginDTO (record)"]
    G --> I["🟢 TokenDTO (record)"]
```

| Cor | Camada | Classes |
|-----|--------|---------|
| 🔵 Azul | Dados | `Usuario`, `UsuarioRepository` |
| 🟠 Laranja | JWT (coração) | `JwtTokenProvider`, `UsuarioService` |
| 🔴 Rosa | Segurança | `JwtAuthFilter`, `SecurityConfig` |
| 🟢 Verde | API | `AuthController`, `LoginDTO`, `TokenDTO` |

---

## 🛠️ PARTE 2 — Implementação Passo a Passo (60 min)

> [!IMPORTANT]
> **Você já tem as dependências no `pom.xml`** (spring-boot-starter-security + jjwt). Não precisa mexer nele.  
> Você também já tem uma classe `User.java` no projeto, mas ela vai precisar de ajustes.

---

### Passo 1 — Preparar o `application.properties` (2 min)

**Onde:** `demo/src/main/resources/application.properties`

**O que adicionar** (além do que já existe):

```properties
# Chave secreta para assinar o JWT (mínimo 32 caracteres para HS256)
jwt.secret=minha-chave-secreta-super-segura-com-pelo-menos-32-chars

# H2 console (pra vc ver os dados no banco)
spring.datasource.url=jdbc:h2:mem:testdb
spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
spring.jpa.hibernate.ddl-auto=update
```

> [!NOTE]
> **Por que `jwt.secret`?** O `JwtTokenProvider` usa `@Value("${jwt.secret}")` pra ler essa chave. É ela que assina os tokens. Em produção seria uma variável de ambiente, mas pra estudo isso basta.

**📝 Anote no caderno:** "O segredo precisa ter pelo menos 32 caracteres porque o algoritmo HS256 exige uma chave de 256 bits (32 bytes)."

---

### Passo 2 — Adaptar a Entidade `Usuario` (5 min)

**Onde:** `demo/src/main/java/com/example/demo/model/`

Você já tem um `User.java`. O problema é que `User` conflita com o `User` do Spring Security e `user` é palavra reservada em alguns bancos. Você tem duas opções:

**Opção A (recomendada):** Renomear `User.java` para `Usuario.java` e adaptar.  
**Opção B:** Manter `User.java` mas mudar o `@Table(name="usuarios")`.

Vamos com a **Opção A**. Crie (ou renomeie) o arquivo `Usuario.java`:

**Pacote:** `com.example.demo.model`

```java
package com.example.demo.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "usuarios")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String senha;
}
```

**📝 Anote no caderno:**
- `@Column(unique = true)` → não pode ter dois usuários com o mesmo email
- `@Builder` → permite criar objetos com `Usuario.builder().email("x").senha("y").build()`
- `@NoArgsConstructor` → JPA exige construtor sem argumentos
- O campo é `senha` e não `password` → no banco fica claro, e o BCrypt cuida de codificar

> [!TIP]
> Depois de criar `Usuario.java`, **delete o `User.java` antigo** e o `UserRepository.java` (que está vazio mesmo). Assim não fica lixo no projeto.

---

### Passo 3 — Criar o `UsuarioRepository` (2 min)

**Onde:** `demo/src/main/java/com/example/demo/repository/UsuarioRepository.java`

```java
package com.example.demo.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.example.demo.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
}
```

**📝 Anote no caderno:**
- `findByEmail` → o Spring Data cria a query automaticamente a partir do nome do método
- Retorna `Optional` → pode ser que não exista usuário com aquele email
- É o mesmo padrão do `InvestimentoRepository` que você já fez

---

### Passo 4 — Criar o `JwtTokenProvider` (10 min) ⭐ CORAÇÃO DO JWT

**Onde:** `demo/src/main/java/com/example/demo/security/JwtTokenProvider.java`

> Crie o pacote `security` dentro de `com.example.demo`

```java
package com.example.demo.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
public class JwtTokenProvider {

    @Value("${jwt.secret}")
    private String segredo;

    // 1) GERAR o token
    public String gerarToken(String email) {
        Date agora = new Date();
        Date expiracao = new Date(agora.getTime() + 86400000); // 24 horas

        return Jwts.builder()
            .setSubject(email)                // quem é o dono do token
            .setIssuedAt(agora)               // quando foi criado
            .setExpiration(expiracao)          // quando vence
            .signWith(                        // assinar com a chave
                Keys.hmacShaKeyFor(segredo.getBytes()),
                SignatureAlgorithm.HS256
            )
            .compact();                       // transforma tudo em String
    }

    // 2) EXTRAIR o email de dentro do token
    public String extrairEmail(String token) {
        return Jwts.parserBuilder()
            .setSigningKey(Keys.hmacShaKeyFor(segredo.getBytes()))
            .build()
            .parseClaimsJws(token)   // se a assinatura for inválida, EXPLODE aqui
            .getBody()
            .getSubject();           // pega o "sub" do payload
    }

    // 3) VALIDAR se o token é legítimo
    public boolean tokenValido(String token) {
        try {
            extrairEmail(token);  // se não lançar exceção, tá válido
            return true;
        } catch (Exception e) {
            return false;         // expirado, assinatura errada, etc.
        }
    }
}
```

**📝 Anote no caderno — o fluxo interno:**
```
gerarToken("joao@email.com")
  → pega a data atual
  → define expiração (agora + 24h)  
  → monta: HEADER + PAYLOAD(sub=joao@email.com) + ASSINATURA(segredo)
  → retorna a string do token

extrairEmail(token)
  → pega o segredo
  → tenta decodificar e conferir a assinatura
  → se OK, retorna o "sub" (email)
  → se NÃO, lança exceção

tokenValido(token)
  → chama extrairEmail()
  → se não deu exceção → true
  → se deu exceção → false
```

> [!NOTE]
> O número `86400000` = 24 × 60 × 60 × 1000 milissegundos = 1 dia. Pra estudo, está ótimo.

---

### Passo 5 — Criar o `UsuarioService` (5 min)

**Onde:** `demo/src/main/java/com/example/demo/service/UsuarioService.java`

```java
package com.example.demo.service;

import com.example.demo.repository.UsuarioRepository;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Service
public class UsuarioService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        var usuario = usuarioRepository.findByEmail(email)
            .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado: " + email));

        return new User(
            usuario.getEmail(),
            usuario.getSenha(),
            new ArrayList<>()   // sem roles por enquanto
        );
    }
}
```

**📝 Anote no caderno:**
- `UserDetailsService` é uma interface do Spring Security. O Spring usa ela pra perguntar: "me dá os dados desse usuário"
- `loadUserByUsername` → apesar do nome, estamos buscando por **email** (o "username" é o email no nosso caso)
- `new User(email, senha, authorities)` → esse `User` é o `org.springframework.security.core.userdetails.User`, NÃO é a nossa entidade
- `new ArrayList<>()` → lista vazia de permissões. Se quisesse roles, seria `List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))`

---

### Passo 6 — Criar o `JwtAuthFilter` (10 min) ⭐ O SEGURANÇA DA PORTA

**Onde:** `demo/src/main/java/com/example/demo/security/JwtAuthFilter.java`

```java
package com.example.demo.security;

import com.example.demo.service.UsuarioService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final UsuarioService usuarioService;

    public JwtAuthFilter(JwtTokenProvider jwtTokenProvider, UsuarioService usuarioService) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.usuarioService = usuarioService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
                                    throws ServletException, IOException {

        // 1) Pega o token do header
        String token = extrairToken(request);

        // 2) Se tem token E é válido...
        if (token != null && jwtTokenProvider.tokenValido(token)) {

            // 3) Extrai o email de dentro do token
            String email = jwtTokenProvider.extrairEmail(token);

            // 4) Carrega o usuário do banco
            UserDetails usuario = usuarioService.loadUserByUsername(email);

            // 5) Diz pro Spring: "esse cara está autenticado"
            UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(
                    usuario, null, usuario.getAuthorities()
                );
            SecurityContextHolder.getContext().setAuthentication(auth);
        }

        // 6) Continua a cadeia de filtros (sempre, com ou sem token)
        filterChain.doFilter(request, response);
    }

    private String extrairToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);  // remove "Bearer "
        }
        return null;
    }
}
```

**📝 Anote no caderno — o fluxo de cada requisição:**
```
Requisição chega → doFilterInternal()
  │
  ├─ Tem header "Authorization: Bearer xxx"?
  │   NÃO → filterChain.doFilter() → Spring Security vê que não tem autenticação
  │          → se a rota exige auth → 401
  │          → se a rota é pública → passa normal
  │
  │   SIM → token é válido?
  │       NÃO → ignora, mesmo efeito de não ter token
  │       SIM → extrai email → busca no banco → seta autenticação
  │             → filterChain.doFilter() → Spring Security vê que TEM auth → passa
```

> [!NOTE]
> `OncePerRequestFilter` garante que o filtro roda **uma vez só** por requisição, mesmo que haja redirecionamentos internos.

---

### Passo 7 — Criar o `SecurityConfig` (10 min)

**Onde:** `demo/src/main/java/com/example/demo/security/SecurityConfig.java`

```java
package com.example.demo.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/auth/**").permitAll()   // login e register: público
                .requestMatchers("/h2-console/**").permitAll() // H2 console: público
                .anyRequest().authenticated()               // todo o resto: precisa de token
            )
            .headers(headers -> headers.frameOptions(f -> f.disable())) // H2 console precisa
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:5173"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        return new UrlBasedCorsConfigurationSource() {{
            registerCorsConfiguration("/**", config);
        }};
    }
}
```

**📝 Anote no caderno:**
- `"/auth/**"` → tudo que começa com `/auth/` é público (login, register)
- `anyRequest().authenticated()` → todo o resto precisa de token
- `addFilterBefore(jwtAuthFilter, ...)` → coloca nosso filtro ANTES do filtro padrão do Spring
- `PasswordEncoder` → bean que o Spring usa pra codificar e comparar senhas com BCrypt
- O CORS agora fica AQUI (na config de segurança) e não mais no `CorsConfig.java`

> [!WARNING]
> **Depois de criar o `SecurityConfig`, delete ou comente o `CorsConfig.java` antigo.** Com o Security ativado, o CORS precisa ser configurado na cadeia de segurança. Se os dois existirem, pode dar conflito.

---

### Passo 8 — Criar os DTOs (2 min)

**Onde:** `demo/src/main/java/com/example/demo/model/`

Dois records de uma linha, no mesmo estilo do `InvestimentoRequestDTO`:

**`LoginDTO.java`:**
```java
package com.example.demo.model;

public record LoginDTO(String email, String senha) {}
```

**`TokenDTO.java`:**
```java
package com.example.demo.model;

public record TokenDTO(String token) {}
```

**📝 Anote no caderno:** Records são classes imutáveis. O Java gera getter, equals, hashCode e toString automaticamente. É o jeito mais limpo de fazer DTO.

---

### Passo 9 — Criar o `AuthController` (10 min) ⭐ A BILHETERIA

**Onde:** `demo/src/main/java/com/example/demo/controller/AuthController.java`

```java
package com.example.demo.controller;

import com.example.demo.model.LoginDTO;
import com.example.demo.model.TokenDTO;
import com.example.demo.model.Usuario;
import com.example.demo.repository.UsuarioRepository;
import com.example.demo.security.JwtTokenProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UsuarioRepository usuarioRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UsuarioRepository usuarioRepository,
                          JwtTokenProvider jwtTokenProvider,
                          PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.jwtTokenProvider = jwtTokenProvider;
        this.passwordEncoder = passwordEncoder;
    }

    // CADASTRO
    @PostMapping("/register")
    public ResponseEntity<String> register(@RequestBody LoginDTO dto) {
        if (usuarioRepository.findByEmail(dto.email()).isPresent()) {
            return ResponseEntity.badRequest().body("Email já cadastrado");
        }

        Usuario usuario = Usuario.builder()
            .email(dto.email())
            .senha(passwordEncoder.encode(dto.senha()))  // NUNCA salva senha pura!
            .build();

        usuarioRepository.save(usuario);
        return ResponseEntity.ok("Usuário cadastrado com sucesso");
    }

    // LOGIN
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginDTO dto) {
        var usuario = usuarioRepository.findByEmail(dto.email());

        if (usuario.isEmpty()) {
            return ResponseEntity.status(401).body("Email não encontrado");
        }

        // Compara a senha digitada com o hash do banco
        if (!passwordEncoder.matches(dto.senha(), usuario.get().getSenha())) {
            return ResponseEntity.status(401).body("Senha incorreta");
        }

        String token = jwtTokenProvider.gerarToken(dto.email());
        return ResponseEntity.ok(new TokenDTO(token));
    }
}
```

**📝 Anote no caderno:**
- `passwordEncoder.encode(senha)` → transforma "123456" em "$2a$10$xK9Dz..." (hash irreversível)
- `passwordEncoder.matches(senhaDigitada, hashDoBanco)` → compara sem decodificar
- O `register` é público (está em `/auth/`) → qualquer um pode se cadastrar
- O `login` retorna o token dentro de um `TokenDTO` → o frontend guarda e usa nas próximas requisições

---

## 🧪 PARTE 3 — Testando no Postman (15 min)

### Checklist antes de testar

- [ ] Deletou/comentou o `CorsConfig.java`?
- [ ] Deletou o `User.java` e `UserRepository.java` antigos?
- [ ] Tem o `jwt.secret` no `application.properties`?
- [ ] Projeto sobe sem erro?

### Teste 1: Registrar um usuário

```
POST http://localhost:8080/auth/register
Content-Type: application/json

{
    "email": "joao@email.com",
    "senha": "123456"
}
```

**Esperado:** `200 OK` → "Usuário cadastrado com sucesso"

### Teste 2: Fazer login

```
POST http://localhost:8080/auth/login
Content-Type: application/json

{
    "email": "joao@email.com",
    "senha": "123456"
}
```

**Esperado:** `200 OK` →
```json
{
    "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOi..."
}
```

**📝 Copie esse token!**

### Teste 3: Acessar rota protegida SEM token

```
GET http://localhost:8080/api/investimento
```

**Esperado:** `401 Unauthorized` (ou `403 Forbidden`)

### Teste 4: Acessar rota protegida COM token

```
GET http://localhost:8080/api/investimento
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOi...
```

> No Postman: aba **Authorization** → Type: **Bearer Token** → cole o token

**Esperado:** `200 OK` + lista de investimentos (pode estar vazia, tudo bem)

### Teste 5: Verificar no H2 Console

Acesse `http://localhost:8080/h2-console` no navegador:
- JDBC URL: `jdbc:h2:mem:testdb`
- User: `sa`
- Password: (vazio)
- Rode: `SELECT * FROM USUARIOS;`
- Veja que a senha está como hash BCrypt, não como texto puro

---

## 🗺️ Resumo do Fluxo Completo

```mermaid
sequenceDiagram
    participant C as Cliente (Postman)
    participant AC as AuthController
    participant JTP as JwtTokenProvider
    participant DB as Banco (H2)
    participant F as JwtAuthFilter
    participant IC as InvestimentoController

    Note over C,IC: 1. CADASTRO
    C->>AC: POST /auth/register {email, senha}
    AC->>DB: Salva usuario (senha como BCrypt hash)
    AC-->>C: "Cadastrado com sucesso"

    Note over C,IC: 2. LOGIN
    C->>AC: POST /auth/login {email, senha}
    AC->>DB: Busca por email
    AC->>AC: passwordEncoder.matches(senha, hash)
    AC->>JTP: gerarToken(email)
    JTP-->>AC: "eyJhbGci..."
    AC-->>C: {token: "eyJhbGci..."}

    Note over C,IC: 3. REQUISIÇÃO PROTEGIDA
    C->>F: GET /api/investimento + Bearer token
    F->>JTP: tokenValido(token)?
    JTP-->>F: true
    F->>F: Seta autenticação no SecurityContext
    F->>IC: Requisição passa
    IC-->>C: 200 OK + dados
```

---

## 📋 Checklist Final de Arquivos

Quando terminar, seu pacote deve estar assim:

```
com.example.demo/
├── DemoApplication.java          (já existia)
├── config/
│   └── (CorsConfig.java deletado ou comentado)
├── controller/
│   ├── InvestimentoController.java  (já existia, não mexe)
│   └── AuthController.java         ✅ NOVO
├── model/
│   ├── Investimento.java            (já existia)
│   ├── InvestimentoRequestDTO.java  (já existia)
│   ├── InvestimentoResponseDTO.java (já existia)
│   ├── Usuario.java                 ✅ NOVO (substituiu User.java)
│   ├── LoginDTO.java                ✅ NOVO
│   └── TokenDTO.java                ✅ NOVO
├── repository/
│   ├── InvestimentoRepository.java  (já existia)
│   └── UsuarioRepository.java       ✅ NOVO (substituiu UserRepository.java)
├── security/                        ✅ PACOTE NOVO
│   ├── JwtTokenProvider.java        ✅ NOVO
│   ├── JwtAuthFilter.java           ✅ NOVO
│   └── SecurityConfig.java          ✅ NOVO
└── service/
    ├── InvestimentoService.java     (já existia)
    ├── SseService.java              (já existia)
    └── UsuarioService.java          ✅ NOVO
```

**Total: 7 classes novas + 2 records + 1 propriedade no properties**

---

## 💡 Pra Ir Além (depois que funcionar)

Quando quiser expandir, as próximas coisas seriam:
1. **Roles/Permissões** — adicionar campo `role` no `Usuario` e usar `@PreAuthorize("hasRole('ADMIN')")`
2. **Refresh Token** — token de curta duração + token pra renovar
3. **Frontend com token** — usar Axios interceptors pra enviar o token automaticamente
4. **Tratar o SSE com token** — EventSource não suporta headers, precisa de workaround

Mas isso fica pra depois. Primeiro faz funcionar o básico! 🎯
