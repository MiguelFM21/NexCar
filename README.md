<p align="center">
  <img src="backend/static/img/nexcar.png" alt="Logótipo NexCar" width="260">
</p>

# NexCar

Sistema IoT de monitorização automóvel em tempo quase real. Dois ESP8266 leem os sensores do veículo, acionam atuadores localmente (ventoinha, limpa-para-brisas, luzes e alarme) e publicam os dados por MQTT. Uma API REST em Flask guarda o histórico e serve uma aplicação web e uma app Android.

Projeto Integrado de Telecomunicações, Licenciatura em Engenharia de Telecomunicações e Informática, Universidade do Minho (2024/25).

<!-- VÍDEO: substituir LINK_DO_VIDEO e remover este comentário para a linha aparecer.
**[▶ Ver o vídeo de demonstração (2:38)](LINK_DO_VIDEO)**
-->

![Dashboard web de um veículo](docs/img/web-dashboard.jpg)

## Funcionalidades

- **Dashboard por veículo:** temperatura, humidade e distância em gráficos; fogo, colisão, chuva e movimento como eventos. Filtros por período e estatísticas.
- **Comparação entre veículos** e exportação para CSV e PDF.
- **Área do cliente:** gestão de veículos, meteorologia, e mapa com trânsito e postos de combustível próximos.
- **Área de administração:** todos os veículos, pesquisa por cliente e resposta às dúvidas enviadas por chat.
- **App Android nativa** com dashboards, gestão de veículos e área de administração.
- **Simulador de sensores**, para usar o sistema sem hardware.

## Arquitetura

```mermaid
flowchart LR
    subgraph Veículo
        N1["ESP8266 nº 1<br/>temperatura, humidade, distância,<br/>chama, movimento"]
        N2["ESP8266 nº 2<br/>acelerómetro, chuva, luz"]
        A1["Ventoinha, buzzer"]
        A2["Servo (limpa-para-brisas), LED"]
        N1 --> A1
        N2 --> A2
    end
    SIM["publisher.py<br/>(simulador)"]
    MQ(["Broker MQTT<br/>Mosquitto"])
    SUB["subscriber_api.py<br/>agrega as leituras"]
    API["API REST<br/>Flask + JWT"]
    DB[("SQLite")]
    WEB["Aplicação web"]
    APP["App Android"]

    N1 -- "nexcar/sensor/*" --> MQ
    N2 -- "nexcar/sensor/*" --> MQ
    SIM -- "/simulados/*" --> MQ
    MQ --> SUB
    SUB -- "HTTP POST" --> API
    API <--> DB
    WEB <-- "HTTP" --> API
    APP <-- "HTTP" --> API
```

- **As decisões de atuação são tomadas no ESP8266.** Os limpa-para-brisas ou o alarme de proximidade não dependem do servidor para reagir.
- **A colisão é detetada por variação da aceleração (jerk) e giroscópio**, com três leituras consecutivas de confirmação para reduzir falsos positivos.
- **O subscriber é um cliente da API.** Junta os valores que chegam em tópicos separados, envia uma leitura completa e renova o JWT quando este está a expirar.

## Stack

| Camada | Tecnologias |
| --- | --- |
| Firmware | C++ (Arduino), ESP8266, PubSubClient |
| Sensores | SHT3x, HC-SR04, PIR HC-SR501, sensor de chama IR, MPU6050, sensor de chuva, LDR |
| Mensagens | MQTT (Mosquitto), paho-mqtt |
| Backend | Python, Flask, SQLAlchemy, Flask-JWT-Extended, marshmallow, SQLite |
| Web | HTML, CSS, JavaScript, Chart.js, jsPDF, Google Maps |
| Android | Kotlin, Retrofit, Coroutines, MPAndroidChart |

## Screenshots

| Área do cliente | Administração |
| --- | --- |
| ![Área do cliente com mapa e chat](docs/img/web-area-cliente.jpg) | ![Lista de carros e chat de administração](docs/img/web-admin.jpg) |
| **Comparação de veículos** | **Protótipo** |
| ![Comparação da temperatura de dois veículos](docs/img/web-comparacao.jpg) | ![Sensores e atuadores montados em breadboard](docs/img/hardware.jpg) |

<p align="center">
  <img src="docs/img/android-dashboard.png" alt="App Android: dashboard" width="240">
  &nbsp;&nbsp;
  <img src="docs/img/android-admin.png" alt="App Android: administração" width="240">
</p>

## Estrutura do repositório

```text
backend/    API REST, aplicação web, subscriber MQTT e simulador
firmware/   Código dos dois ESP8266
android/    App Android
docs/       Relatório, poster, imagens e legendas do vídeo
```

## Como executar

### 1. Backend

Requer Python 3.10+ e um broker MQTT na porta 1883. Com Docker:

```bash
docker run --rm -p 1883:1883 eclipse-mosquitto:2 mosquitto -c /mosquitto-no-auth.conf
```

Este broker aceita ligações sem autenticação: usar apenas numa rede de confiança.

Noutro terminal:

```bash
cd backend
python -m venv .venv
source .venv/bin/activate        # Windows: .venv\Scripts\activate
pip install -r requirements.txt
cp .env.example .env
```

Preencher no `.env` as chaves `SECRET_KEY` e `JWT_SECRET_KEY`, e escolher `NEXCAR_USER` e `NEXCAR_PASSWORD` para o subscriber. Depois, criar as contas (o comando pede a password) e arrancar o servidor:

```bash
flask --app app create-user admin --role admin
flask --app app create-user iot --role iot      # as credenciais definidas em NEXCAR_USER/PASSWORD
python app.py
```

A aplicação fica em <http://localhost:3000>. A base de dados é criada no primeiro arranque.

### 2. Dados simulados

Registar uma conta na aplicação web, adicionar um veículo e, em dois terminais com o ambiente virtual ativo:

```bash
python subscriber_api.py   # fica em execução
python publisher.py 1      # envia 50 leituras para o veículo com ID 1
```

### 3. Firmware (opcional)

Em cada pasta de `firmware/`, copiar `secrets.example.h` para `secrets.h` e preencher a rede Wi-Fi e o IP do broker. Compilar no Arduino IDE com o suporte para ESP8266 e as bibliotecas PubSubClient, Adafruit SHT31 e Adafruit MPU6050. As leituras reais são associadas ao veículo com ID 1.

### 4. App Android (opcional)

Abrir `android/` no Android Studio e definir o endereço do servidor em `BASE_URL` ([NetworkClient.kt](android/app/src/main/java/com/example/nexcar/auth/data/NetworkClient.kt)). Para aceder a partir do telemóvel, usar `HOST=0.0.0.0` no `.env` do backend.

## API

Todos os endpoints têm o prefixo `/api/v1` e, à exceção do registo e do login, exigem `Authorization: Bearer <token>`.

| Método | Endpoint | Descrição |
| --- | --- | --- |
| POST | `/auth/register` | Criar conta de cliente |
| POST | `/auth/login` | Obter o token JWT |
| GET | `/me` | Perfil do utilizador autenticado |
| GET, POST | `/cars` | Listar ou adicionar veículos |
| DELETE | `/cars/{id}` | Remover veículo |
| GET, POST | `/cars/{id}/sensors` | Consultar ou registar leituras |
| GET | `/cars/{id}/sensors/latest` | Última leitura |
| GET, POST | `/questions` | Listar ou enviar dúvidas |
| POST | `/questions/{id}/response` | Responder a uma dúvida (admin) |

Os clientes só acedem aos seus próprios veículos; o administrador acede a todos.

## Resultados e limitações

Nos testes descritos no [relatório](docs/relatorio.pdf), a latência média das mensagens MQTT foi de cerca de 50 ms, com menos de 1% de perdas até 20 publicadores, e a API respondeu em menos de 200 ms com 30 clientes em simultâneo.

- O dashboard web atualiza por polling a cada 10 segundos. Os clientes web e Android já tratam eventos Socket.IO, dos quais dependem as notificações da app, mas o servidor ainda não os emite no fluxo atual.
- O sensor de chama por infravermelhos dá falsos positivos com luz solar direta.
- O broker é usado sem autenticação nem TLS, e o servidor incluído é o de desenvolvimento do Flask.

## Documentação

[Relatório](docs/relatorio.pdf) · [Poster](docs/poster.pdf)

## Autores

José Novais, Miguel Machado e Tiago Diogo
