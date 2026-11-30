import streamlit as st

st.title("Privacidade")
st.caption(
    "Texto da Governança de Dados (docs/governanca.md, seção 10). Os prazos marcados como proposta "
    "ainda dependem de aprovação."
)

st.subheader("Quais dados o sistema coleta")
st.markdown(
    "- **Sobre a gestação:** apenas os dados do pré-natal e do histórico obstétrico, usados para estimar o "
    "risco de baixo peso ao nascer: idade, escolaridade, estado civil, tipo de gravidez, mês de início do "
    "pré-natal e histórico de gestações, partos e perdas. O formulário **não pede** nome, CPF, endereço, "
    "telefone nem data de nascimento.\n"
    "- **Sobre quem usa o sistema:** nome, e-mail e perfil da conta, além do registro de acessos (quem fez cada "
    "ação e quando).\n"
    "- **Resultado de cada predição:** faixa de risco, pontuação do modelo, principais fatores, versão do modelo, data e hora."
)

st.subheader("Para que os dados são usados")
st.write(
    "Para apoiar a equipe da UBS a priorizar o acompanhamento pré-natal e para permitir a auditoria do uso do "
    "sistema. O resultado é apoio à decisão e **não substitui a avaliação clínica**."
)

st.subheader("Por quanto tempo são guardados")
st.write(
    "O histórico das predições é guardado por **5 anos** a partir da data de cada predição (proposta). Depois "
    "desse prazo, os registros identificáveis são excluídos. Dados agregados e sem identificação podem ser "
    "mantidos para estatística."
)

st.subheader("Quem acessa")
st.markdown(
    "- **Operador:** faz predições e vê apenas as próprias.\n"
    "- **Gestor/auditor:** vê o histórico geral, os pedidos de revisão e o registro de acessos, sem poder "
    "alterar os registros.\n"
    "- O acesso é controlado pelo servidor conforme o perfil. As senhas nunca são guardadas em texto: o sistema "
    "guarda só um hash (BCrypt), que não permite recuperar a senha original."
)

st.subheader("Revisão de decisão automatizada")
st.write(
    "Conforme o art. 20 da LGPD, é possível pedir a revisão humana de qualquer resultado pelo botão "
    "**Solicitar revisão humana**, na tela de resultado, informando o motivo. O pedido e a resposta do gestor "
    "ficam registrados, e o gestor responde em até **5 dias úteis** (proposta)."
)
