package br.pucminas.plantao.modelo.entidades;

import br.pucminas.plantao.modelo.cifra.CampoCifrado;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** A person who came to the unit. Name and CPF are stored encrypted (section 18). */
@Entity
@Table(name = "paciente")
public class Paciente {

    private static final Set<String> PARTICULAS = Set.of("da", "das", "de", "do", "dos", "e");

    @Id
    private UUID id;

    @Convert(converter = CampoCifrado.class)
    @Column(name = "nome_cifrado", nullable = false)
    private String nome;

    private String nomeSocial;

    private LocalDate nascimento;

    @Convert(converter = CampoCifrado.class)
    @Column(name = "cpf_cifrado")
    private String cpf;

    private String cpfHash;

    private String cns;

    protected Paciente() {
    }

    public Paciente(String nome, String nomeSocial, LocalDate nascimento, String cpf, String cpfHash, String cns) {
        this.id = UUID.randomUUID();
        this.nome = nome;
        this.nomeSocial = nomeSocial;
        this.nascimento = nascimento;
        this.cpf = cpf;
        this.cpfHash = cpfHash;
        this.cns = cns;
    }

    /**
     * Section 8.2: the panel shows the social name or the first name followed by initials ("Ana S."), never the
     * full name.
     */
    public String nomeExibicao() {
        return abreviar(nomeSocial != null && !nomeSocial.isBlank() ? nomeSocial : nome);
    }

    static String abreviar(String nomeCompleto) {
        String[] partes = nomeCompleto.trim().split("\\s+");
        String iniciais = Arrays.stream(partes).skip(1)
                .filter(parte -> !PARTICULAS.contains(parte.toLowerCase()))
                .map(parte -> parte.substring(0, 1).toUpperCase() + ".")
                .collect(Collectors.joining(" "));
        return iniciais.isEmpty() ? partes[0] : partes[0] + " " + iniciais;
    }

    public UUID getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getNomeSocial() {
        return nomeSocial;
    }

    public LocalDate getNascimento() {
        return nascimento;
    }

    public String getCpf() {
        return cpf;
    }

    public String getCns() {
        return cns;
    }
}
