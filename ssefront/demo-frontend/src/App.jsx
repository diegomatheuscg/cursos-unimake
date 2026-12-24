import { useState, useEffect } from 'react'
import axios from 'axios';

import './App.css'

const api = axios.create({
  baseURL: 'http://localhost:8080/api/investimento'
});

const formStyle = {
  display: 'flex',
  flexDirection: 'column',
  width: '100px',
  alignItems: 'center',
  margin: '0px auto',
  gap: '10px'
};

function App() {
  const [aoVivo, setAoVivo] = useState(false);
  const [investimentos, setInvestimentos] = useState([]);
  const [formData, setFormData] = useState({
    valorInicial: 0,
    prazoMeses: 0,
    taxaJuros: 0
  });

  const carregar = async () => {
    try {
      const response = await api.get('');
      setInvestimentos(response.data);
      console.log(response.data);
    } catch (err) {
      console.error('Erro no GET', err);
    }
  };

  useEffect(() => {
    carregar();

    const source = new EventSource(`${api.defaults.baseURL}/stream`);

    source.addEventListener('conectado', () => setAoVivo(true));
    source.addEventListener('investimento-alterado', () => {
      console.log('alterado, recarregando');
      carregar();
    });

    source.onerror = () => setAoVivo(false);

    return () => source.close();
  }, []);

  const handleSubmit = async (e) => {
    e.preventDefault();

    if (!formData.valorInicial || !formData.prazoMeses || !formData.taxaJuros) {
      return;
    }

    try {
      await api.post('', formData);
      setFormData({ valorInicial: 0, prazoMeses: 0, taxaJuros: 0 });
    } catch (err) {
      console.log("Erro ao salvar o investimento", err);
    }
  }

  return (
    <>
      <div style={{ fontFamily: 'sans-serif', maxWidth: 500, margin: '40px auto' }}>
        <div style={{ marginBottom: 20 }}>
          <p>Status SSE:
            <strong style={{ color: aoVivo ? 'green' : 'red' }}>
              {aoVivo ? 'CONECTADO' : 'DESCONECTADO'}
            </strong></p>
        </div>
      </div>
      <div>
        <form onSubmit={handleSubmit} style={formStyle}>
          <label>Valor Inicial</label>
          <input value={formData.valorInicial} onChange={(e) => setFormData((prev) => ({
            ...prev,
            valorInicial: Number(e.target.value)
          }))}></input>

          <label>Prazo em Meses</label>
          <input value={formData.prazoMeses} onChange={(e) => setFormData((prev) => ({
            ...prev,
            prazoMeses: Number(e.target.value)
          }))}></input>

          <label>Taxa de Juros</label>
          <input value={formData.taxaJuros} onChange={(e) => setFormData((prev) => ({
            ...prev,
            taxaJuros: Number(e.target.value)
          }))}></input>

          <button type="submit">Salvar</button>
        </form>
      </div>
      <div>
        <table>
          <thead>
            <tr>
              <th>Valor Inicial</th>
              <th>Prazo em Meses</th>
              <th>Taxa de Juros</th>
              <th>Valor Final</th>
            </tr>
          </thead>
          <tbody>
            {investimentos.length > 0 ? (
              investimentos.map((i, index) => (
                <tr key={index}>
                  <td>{i.valorInicial}</td>
                  <td>{i.prazoMeses}</td>
                  <td>{i.taxaJuros}</td>
                  <td>{i.valorFinal}</td>
                </tr>
              ))
            ) : (
              <tr>
                <td colSpan="4">Nenhum lançamento encontrado.</td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </>
  )
}

export default App
