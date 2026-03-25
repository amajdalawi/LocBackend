package com.example.demo.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "language_stat")
@Getter
@Setter
public class LanguageStat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "language_name", nullable = false)
    private String languageName;

    @Column(nullable = false)
    private Integer code;

    @Column(nullable = false)
    private Integer comments;

    @Column(nullable = false)
    private Integer blanks;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "repo_analysis_id", nullable = false)
    private RepoAnalysis repoAnalysis;
}