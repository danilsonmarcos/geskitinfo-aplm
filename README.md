# geskitinfo-aplm
Todo percurso do grupo 3 para a cadeira de Aplicações Moveis no que toca ao desenvolvimento do projecto GesKitInfo será colocado aqui.

## Arrancar o servidor

É preciso o JDK 21. Na pasta do projecto:

| Sistema | Arrancar | Recomeçar com os dados de teste |
|---|---|---|
| Windows | `iniciar-servidor.bat` | `iniciar-servidor.bat limpar` |
| Linux e macOS | `sh iniciar-servidor.sh` | `sh iniciar-servidor.sh limpar` |

O servidor está pronto quando aparece "Started" e pára com Ctrl+C. A opção `limpar` não apaga nada: guarda a base de dados anterior em `servidor/data/antiga-N`.

## Instalar a app

Em `app-android`, com o emulador ligado (em Linux e macOS, `./gradlew`):

```
.\gradlew.bat installDebug
```

Num telemóvel real, ligado à mesma rede do computador, indique o endereço que o script mostra:

```
.\gradlew.bat installDebug -PservidorUrl=http://IP_DO_PC:8080
```

Se o telemóvel não chegar ao servidor, autorize o Java na firewall do Windows.

## Dados de teste

São criados no primeiro arranque, quando a base de dados está vazia. Servem só para desenvolvimento e demonstração.

| Conta | Email | Palavra-passe |
|---|---|---|
| Técnico do DTI | `tecnico.dti@isptec.co.ao` | `Tecnico2026` |
| Solicitante | `solicitante.teste@isptec.co.ao` | `Solicitante2026` |
| Colega | `colega.teste@isptec.co.ao` | `Solicitante2026` |

| Equipamentos | Estado |
|---|---|
| `EQ-0004`, `EQ-0005`, `EQ-0007` a `EQ-0012` | Disponíveis |
| `EQ-0001`, `EQ-0002`, `EQ-0003` | Emprestados |
| `EQ-0006` | Avariado |

| Pedidos do solicitante | Situação |
|---|---|
| `PED-DEMO-0001` | Por devolver, dentro do prazo |
| `PED-DEMO-0002` | Por devolver, atrasado |
| `PED-DEMO-0003` | Devolvido |
| `PED-DEMO-0004` | Arquivado, depois de repassado |

As etiquetas QR dos equipamentos estão em [dados-de-teste/etiquetas-equipamentos.html](dados-de-teste/etiquetas-equipamentos.html): abra no navegador ou imprima.
