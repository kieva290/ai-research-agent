# ai-research-agent

Building an AI Research Agent with SpringBoot, SpringAi, Ollama, DeepSeek,

the agent pre-loads technology subreddits from Reddit, then uses DeepSeek to analyze the scrapped posts,

and surface emerging trends, startup ideas, and technology signals,

# To run the application, you need to have Docker Desktop installed, and up and running

follow this link to install Docker Desktop [official Docker documentation](https://docs.docker.com/engine/install/)

```bash  
docker compose up -d
``` 
to startup the Postgres database container

## Overview

This application is built using Spring Boot, Spring Ai, Ollama, DeepSeek,

the research project demonstrates the use of DeepSeek LLM-powered analysis,

## Setup project

the application starts up by pre-loading "scrapped data" of "technology subreddits" from Reddit,

this data is contained in the "redditSampleDataset.json", which l managed to generate via Apify, [website https://apify.com/],

these technology subreddits are loaded into the Postgres database, and stored inside this table "scraped_posts",

### Ollama setup

follow this link to download and install Ollama [official Ollama documentation](https://ollama.com/)

For the LLM, we use Ollama, the system also need to have Ollama installed.

Once Ollama is up and running, run the command

```bash  
ollama run deepseek-r1
``` 
on the command line,

this will download and run the "deepseek-r1", model and start the Ollama server.

the "application.yml" file has configuration for Ollama,

also run this command

### Testing via Postman

Once the application is up and running, you can make a Post request via Postman,

using this url "http://localhost:9191/api/scrape/run";

this will send a request to DeepSeek LLM via Ollama, supplying the "subreddits, as well as prompt message",

to start analysing the subreddits and respond with trend-topics, and trend-analysis.