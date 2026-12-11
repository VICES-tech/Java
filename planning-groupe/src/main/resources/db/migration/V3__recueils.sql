-- =====================================================================
-- Recueils de chants : chaque chant peut indiquer son recueil et son numéro,
-- par exemple « JEM » (J'aime l'Éternel) n° 245, ou « ATG » (À toi la gloire) n° 12.
-- =====================================================================

alter table chant add column recueil varchar(100);
alter table chant add column numero varchar(20);

create index ix_chant_recueil_numero on chant (recueil, numero);
