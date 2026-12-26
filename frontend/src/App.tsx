import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import Layout from './components/Layout'
import AgentRunPage from './pages/AgentRunPage'
import DeliverablePage from './pages/DeliverablePage'
import DesignPage from './pages/DesignPage'
import LoginPage from './pages/LoginPage'
import PastDesignPage from './pages/PastDesignPage'
import ProjectListPage from './pages/ProjectListPage'
import ProjectPage from './pages/ProjectPage'
import RequirementPage from './pages/RequirementPage'

// Screen URLs that can be opened directly must also be listed in SpaController and SecurityConfig.
function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<Layout />}>
          <Route path="/" element={<ProjectListPage />} />
          <Route path="/projects/:id" element={<ProjectPage />} />
          <Route path="/projects/:id/requirements" element={<RequirementPage />} />
          <Route path="/projects/:id/agent-runs" element={<AgentRunPage />} />
          <Route path="/projects/:id/deliverables/:deliverableId" element={<DeliverablePage />} />
          <Route path="/projects/:id/design" element={<DesignPage />} />
          <Route path="/projects/:id/designs/:designId" element={<PastDesignPage />} />
        </Route>
        <Route path="/login" element={<LoginPage />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  )
}

export default App
